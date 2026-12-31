package com.example.trackifyandroidstudio

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import com.google.android.material.slider.LabelFormatter
import com.google.android.material.slider.Slider
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Un sitio cerca del que los demás no ven las rutas: se mueve el mapa hasta que el centro cae encima. Si es el primero, propone
 * la salida que más se repite. Devuelve RESULT_OK si se guarda.
 */
class SitioOcultoActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_SITIO = "extra_sitio"
        private const val EXTRA_PRIMERO = "extra_primero"
        private const val LATITUD = "latitud"
        private const val LONGITUD = "longitud"
        private const val TOCADO = "tocado"
        private const val POR_DEFECTO_M = 1500
        private const val PASO_M = 500
        /** Desde más lejos no se puede acertar con una casa. */
        private const val ZOOM_MINIMO = 11.0

        fun intent(context: Context, sitio: Sitio? = null, primero: Boolean = false): Intent =
            Intent(context, SitioOcultoActivity::class.java).putExtra(EXTRA_SITIO, sitio).putExtra(EXTRA_PRIMERO, primero)
    }

    private var sitio: Sitio? = null
    private var guardando = false

    /** Lo elegido; null hasta que haya algo. */
    private var lugar: Pair<Double, Double>? = null
    /** Ya lo ha puesto a mano: la propuesta y el GPS no se lo cambian. */
    private var tocado = false
    private var buscandome = false

    private lateinit var mapa: MapaRuta
    private lateinit var circulo: CirculoSitioView
    private lateinit var etNombre: TextInputEditText
    private lateinit var slider: Slider
    private lateinit var tvAviso: TextView
    private lateinit var btnGuardar: MaterialButton
    private lateinit var posicion: PosicionActual
    private var pixelesPorMetro = 0f

    private val permiso = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { dados ->
        if (dados.values.any { it }) buscarme() else avisar("Sin el permiso de ubicación, mueve tú el mapa hasta el sitio")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapaRutaHelper.inicializar(this) // antes de inflar el MapView
        setContentView(R.layout.activity_sitio_oculto)
        prepararFormulario(::cerrar)
        sitio = sitioRecibido()

        circulo = findViewById(R.id.circuloSitio)
        etNombre = findViewById(R.id.etNombreSitio)
        slider = findViewById(R.id.sliderDistancia)
        tvAviso = findViewById(R.id.tvAvisoSitio)
        btnGuardar = findViewById(R.id.btnGuardar)
        mapa = MapaRuta(findViewById(R.id.mapaSitio), this, interactivo = true)
        posicion = PosicionActual(this, alMoverse = ::alEncontrarme, alCambiarAviso = ::alCambiarAviso)

        val primero = intent.getBooleanExtra(EXTRA_PRIMERO, false)
        if (savedInstanceState == null) {
            sitio?.let { lugar = it.latitud to it.longitud }
            etNombre.setText(sitio?.nombre ?: if (primero) "Casa" else "")
            // El deslizador solo admite sus pasos
            slider.value = ((sitio?.distanciaM ?: POR_DEFECTO_M) / PASO_M.toFloat()).roundToInt().coerceIn(1, 6) * PASO_M.toFloat()
        } else if (savedInstanceState.containsKey(LATITUD)) {
            lugar = savedInstanceState.getDouble(LATITUD) to savedInstanceState.getDouble(LONGITUD)
            tocado = savedInstanceState.getBoolean(TOCADO)
        }

        slider.setLabelFormatter(LabelFormatter { Formato.alrededor(it.toInt()) })
        slider.addOnChangeListener { _, _, _ -> pintarDistancia() }
        slider.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
            override fun onStartTrackingTouch(slider: Slider) = Unit
            override fun onStopTrackingTouch(slider: Slider) = encajar()
        })
        findViewById<MaterialButton>(R.id.btnMiUbicacion).setOnClickListener { buscarme() }
        btnGuardar.setOnClickListener { guardar() }

        mapa.elegirCentro(::alMoverMapa)
        pintarDistancia()
        pintarAviso()
        // Con el mapa ya medido, para que quepa el círculo entero
        circulo.post { encajar() }
        if (lugar == null && primero) proponerCasa()
    }

    override fun onStop() {
        super.onStop()
        dejarDeBuscarme()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        lugar?.let { (latitud, longitud) ->
            outState.putDouble(LATITUD, latitud)
            outState.putDouble(LONGITUD, longitud)
        }
        outState.putBoolean(TOCADO, tocado)
    }

    private fun sitioRecibido(): Sitio? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        intent.getSerializableExtra(EXTRA_SITIO, Sitio::class.java)
    } else {
        @Suppress("DEPRECATION")
        intent.getSerializableExtra(EXTRA_SITIO) as? Sitio
    }

    private fun distancia() = slider.value.toInt()

    // ---------- El mapa ----------

    private fun alMoverMapa(latitud: Double, longitud: Double, zoom: Double, pixelesPorMetro: Float, dedo: Boolean) {
        this.pixelesPorMetro = pixelesPorMetro
        if (dedo) {
            dejarDeBuscarme()
            val antes = lugar
            // El zoom con los dedos no mueve el centro, pero lo redondea: por eso no cuentan unos metros
            val movido = antes == null || kmEntre(antes.first, antes.second, latitud, longitud) > 0.005
            if (movido) {
                tocado = true
                lugar = if (zoom >= ZOOM_MINIMO) latitud to longitud else null
            }
        }
        circulo.isVisible = lugar != null
        circulo.radioPx = distancia() * pixelesPorMetro
        pintarAviso()
    }

    private fun colocar(latitud: Double, longitud: Double) {
        lugar = latitud to longitud
        encajar()
        pintarAviso()
    }

    /** Centra lo elegido y acerca el mapa hasta que el círculo cabe con algo de aire. */
    private fun encajar() {
        val (latitud, longitud) = lugar ?: return
        val radioDp = min(circulo.width, circulo.height) / 2 / resources.displayMetrics.density * 0.85
        if (radioDp <= 0) return
        // A zoom 0 el mundo entero mide 512 dp, y cada nivel lo dobla
        val metrosPorDp = distancia() / radioDp
        val zoom = ln(40_075_016.7 * cos(Math.toRadians(latitud)) / 512 / metrosPorDp) / ln(2.0)
        mapa.centrarEn(latitud, longitud, zoom.coerceAtLeast(ZOOM_MINIMO))
    }

    private fun pintarDistancia() {
        findViewById<TextView>(R.id.tvDistanciaSitio).text = "Ocultar ${Formato.alrededor(distancia())} alrededor"
        findViewById<TextView>(R.id.tvAyudaDistancia).text = if (distancia() < (sitio?.distanciaM ?: 0)) {
            "Las rutas que ya has publicado seguirán igual de ocultas. El cambio vale para las próximas."
        } else {
            "El círculo real queda algo desplazado a propósito, para que nadie calcule el centro."
        }
        circulo.radioPx = distancia() * pixelesPorMetro
    }

    private fun pintarAviso() {
        btnGuardar.isEnabled = lugar != null && !guardando
        tvAviso.text = when {
            buscandome -> "Buscando tu posición…"
            lugar == null -> "Mueve el mapa hasta el sitio y acércalo"
            !tocado && sitio == null -> "Mueve el mapa si no es aquí"
            else -> ""
        }
        tvAviso.isVisible = tvAviso.text.isNotEmpty()
    }

    // ---------- Propuestas ----------

    private fun proponerCasa() {
        val token = "Bearer " + SessionManager(this).obtenerToken().orEmpty()
        // Si falla no se dice nada: solo era una ayuda
        RetrofitClient.api.obtenerMisRutas(token).responder(this, alFallar = {}) { rutas ->
            if (lugar != null || tocado || buscandome) return@responder
            casaProbable(rutas.orEmpty())?.let { (latitud, longitud) ->
                colocar(latitud, longitud)
                avisar("Es el sitio desde el que más sales")
            }
        }
    }

    private fun buscarme() {
        buscandome = true
        pintarAviso()
        posicion.empezar()
    }

    private fun dejarDeBuscarme() {
        if (!buscandome) return
        buscandome = false
        posicion.parar()
        pintarAviso()
    }

    /** Lo primero que llega puede ser a bulto: se sigue corrigiendo hasta que toque el mapa o guarde. */
    private fun alEncontrarme(latitud: Double, longitud: Double, exacta: Boolean) {
        if (buscandome && exacta) {
            tocado = true
            colocar(latitud, longitud)
        }
    }

    private fun alCambiarAviso(aviso: AvisoPosicion) {
        if (!buscandome) return
        when (aviso) {
            AvisoPosicion.SIN_PERMISO -> {
                dejarDeBuscarme()
                permiso.launch(SensoresMovil.permisos)
            }
            AvisoPosicion.UBICACION_APAGADA -> {
                dejarDeBuscarme()
                Snackbar.make(btnGuardar, "La ubicación del móvil está apagada", Snackbar.LENGTH_LONG).setAnchorView(btnGuardar)
                    .setAction("Activar") { startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }.show()
            }
            else -> Unit
        }
    }

    // ---------- Guardar ----------

    private fun nombre() = etNombre.text?.toString()?.trim().orEmpty()

    private fun guardar() {
        val (latitud, longitud) = lugar ?: return
        dejarDeBuscarme()
        guardando = true
        btnGuardar.isEnabled = false
        btnGuardar.text = "Guardando…"
        val datos = DatosSitio(nombre().ifEmpty { "Sitio oculto" }, latitud, longitud, distancia())
        val llamada = sitio?.let { RetrofitClient.comunidad.editarSitio(it.id, datos) } ?: RetrofitClient.comunidad.crearSitio(datos)
        llamada.responder(this, alFallar = { motivo ->
            guardando = false
            btnGuardar.isEnabled = true
            btnGuardar.text = "Guardar sitio"
            avisar(motivo)
        }) {
            setResult(RESULT_OK)
            finish()
        }
    }

    private fun hayCambios(): Boolean {
        val s = sitio ?: return tocado
        return tocado || nombre() != s.nombre || distancia() != s.distanciaM
    }

    private fun cerrar() {
        if (guardando) return
        if (hayCambios()) preguntarDescartarCambios() else finish()
    }

    private fun avisar(texto: String) =
        Snackbar.make(btnGuardar, texto, Snackbar.LENGTH_LONG).setAnchorView(btnGuardar).show()
}

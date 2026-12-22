package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import coil.load
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.shape.ShapeAppearanceModel
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import org.osmdroid.views.MapView
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Se abre al pulsar Finalizar: resumen de la ruta y sus datos antes de guardarla. La ruta está
 * pausada y en disco, así que cerrar esta pantalla (o la app) no la pierde: se puede seguir grabando,
 * guardar más tarde o descartar. Si falla la subida, lo escrito se queda y se vuelve a intentar.
 */
class GuardarRutaActivity : AppCompatActivity() {

    companion object {
        /** Mensaje que Grabar muestra al volver. */
        const val EXTRA_MENSAJE = "extra_mensaje"
        /** La ruta recién guardada, para poder abrirla desde ese mensaje. */
        const val EXTRA_RUTA = "extra_ruta"
        private const val MAX_FOTOS = 5
    }

    private lateinit var rootView: View
    private lateinit var mapa: MapView
    private lateinit var etNombre: TextInputEditText
    private lateinit var etDescripcion: TextInputEditText
    private lateinit var tilMoto: TextInputLayout
    private lateinit var acMoto: MaterialAutoCompleteTextView
    private lateinit var btnSeguir: MaterialButton
    private lateinit var btnFotos: MaterialButton
    private lateinit var btnGuardar: MaterialButton
    private lateinit var btnDescartar: MaterialButton
    private lateinit var scrollFotos: View
    private lateinit var contenedorFotos: LinearLayout

    private val formatoFecha = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val formatoHora = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val token by lazy { "Bearer " + (SessionManager(this).obtenerToken() ?: "") }
    private val nombrePropuesto by lazy { "Ruta del ${Formato.fecha(formatoFecha.format(Date()))}" }

    private var motoElegida: Long? = null
    /** Con el móvil hay que saber a qué moto va la ruta; con el dispositivo lo sabe el servidor por su serie. */
    private var motoResuelta = false
    private var fotos: List<Uri> = emptyList()
    /** De pulsar Guardar a cerrar la pantalla: ruta y fotos subiéndose. */
    private var ocupada = false

    private val elegirUnaFoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        añadirFotos(listOfNotNull(it))
    }
    private val elegirVariasFotos =
        registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_FOTOS)) { añadirFotos(it) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapaRutaHelper.inicializar(this) // antes de inflar el MapView
        GrabacionRuta.inicializar(this)
        if (GrabacionRuta.grabando) GrabacionRuta.pausar()
        if (!GrabacionRuta.pendiente) { // ya se guardó o se descartó
            finish()
            return
        }
        setContentView(R.layout.activity_guardar_ruta)

        rootView = findViewById(R.id.rootGuardar)
        mapa = findViewById(R.id.mapaGuardar)
        etNombre = findViewById(R.id.etNombreRuta)
        etDescripcion = findViewById(R.id.etDescripcionRuta)
        tilMoto = findViewById(R.id.tilMotoRuta)
        acMoto = findViewById(R.id.acMotoRuta)
        btnSeguir = findViewById(R.id.btnSeguirGrabando)
        btnFotos = findViewById(R.id.btnFotosGuardar)
        btnGuardar = findViewById(R.id.btnGuardarRuta)
        btnDescartar = findViewById(R.id.btnDescartarRuta)
        scrollFotos = findViewById(R.id.scrollFotosGuardar)
        contenedorFotos = findViewById(R.id.contenedorFotosGuardar)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.contenidoGuardar)) { view, insets ->
            val margen = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            view.updatePadding(top = margen.top, bottom = margen.bottom)
            insets
        }

        btnSeguir.setOnClickListener { seguirGrabando() }
        btnFotos.setOnClickListener { elegirFotos() }
        btnGuardar.setOnClickListener { guardar() }
        btnDescartar.setOnClickListener { confirmarDescartar() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!ocupada) seguirGrabando()
            }
        })

        if (savedInstanceState == null) etNombre.setText(nombrePropuesto)
        mostrarResumen()
        prepararMoto()
    }

    override fun onResume() {
        super.onResume()
        if (::mapa.isInitialized) mapa.onResume()
    }

    override fun onPause() {
        super.onPause()
        if (::mapa.isInitialized) mapa.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::mapa.isInitialized) mapa.onDetach()
    }

    // ---------- Resumen ----------

    private fun mostrarResumen() {
        val todos = GrabacionRuta.listaPuntos.map { PuntoResponse(it.latitud, it.longitud, it.velocidad, it.inclinacion, it.lado) }
        val puntos = MapaRutaHelper.puntosValidos(todos)
        findViewById<View>(R.id.tarjetaMapa).isVisible = puntos.size > 1
        if (puntos.size > 1) {
            MapaRutaHelper.prepararMapa(mapa, interactivo = false)
            MapaRutaHelper.pintarTrazada(mapa, todos) // los que no tienen GPS marcan los cortes
        }
        findViewById<View>(R.id.cifraDistancia).pintarCifra("Distancia", Formato.distancia(GrabacionRuta.distanciaKm()))
        findViewById<View>(R.id.cifraDuracion).pintarCifra("En marcha", Formato.enMarcha(GrabacionRuta.segundos))
        findViewById<View>(R.id.cifraMaxima).pintarCifra("Máxima", Formato.inclinacion(inclinacionMaxima()))
    }

    /** Que la máxima nunca salga menor que la de un lado (los lados ven todos los datos). */
    private fun inclinacionMaxima() = maxOf(
        GrabacionRuta.listaPuntos.maxOfOrNull { it.inclinacion } ?: 0.0,
        GrabacionRuta.maximos.izquierda,
        GrabacionRuta.maximos.derecha
    )

    // ---------- Moto ----------

    private fun prepararMoto(alTerminar: (() -> Unit)? = null) {
        if (GrabacionRuta.origen != Origen.MOVIL) {
            motoResuelta = true
            return
        }
        RetrofitClient.api.obtenerMotos(token).enqueue(object : Callback<List<MotoResponse>> {
            override fun onResponse(call: Call<List<MotoResponse>>, response: Response<List<MotoResponse>>) {
                if (isFinishing || isDestroyed) return
                val motos = response.body()?.takeIf { response.isSuccessful }
                if (motos == null) sinListaDeMotos() else ponerMotos(motos)
                alTerminar?.invoke()
            }

            override fun onFailure(call: Call<List<MotoResponse>>, t: Throwable) {
                if (isFinishing || isDestroyed) return
                sinListaDeMotos()
                alTerminar?.invoke()
            }
        })
    }

    private fun ponerMotos(motos: List<MotoResponse>) {
        if (motoResuelta && tilMoto.isVisible) return // ya puede haber elegido
        val sesion = SessionManager(this)
        sesion.guardarMotos(motos.map { it.id })
        motoResuelta = true
        when (val decision = EleccionFuente.motoAlGuardar(motos.map { it.id }, sesion.obtenerUltimaMotoMovil())) {
            is MotoAlGuardar.Directa -> motoElegida = decision.id
            MotoAlGuardar.Ninguna -> motoElegida = null
            is MotoAlGuardar.Elegir -> {
                motoElegida = decision.preseleccion
                val nombres = motos.map { it.nombre.ifBlank { "${it.marca} ${it.modelo}" } }
                acMoto.setSimpleItems(nombres.toTypedArray())
                acMoto.setText(nombres[motos.indexOfFirst { it.id == decision.preseleccion }.coerceAtLeast(0)], false)
                acMoto.setOnItemClickListener { _, _, posicion, _ -> motoElegida = motos[posicion].id }
                tilMoto.isVisible = true
            }
        }
    }

    /** Sin red: con una sola moto en la caché se sabe cuál es; si no, habrá que volver a preguntar al guardar. */
    private fun sinListaDeMotos() {
        val unica = SessionManager(this).obtenerMotos()?.singleOrNull() ?: return
        motoElegida = unica
        motoResuelta = true
    }

    // ---------- Fotos ----------

    private fun elegirFotos() {
        val huecos = MAX_FOTOS - fotos.size
        val soloImagenes = ActivityResultContracts.PickVisualMedia.ImageOnly
        // El selector múltiple de Android exige un máximo de 2 o más
        if (huecos > 1) elegirVariasFotos.launch(PickVisualMediaRequest(soloImagenes, maxItems = huecos))
        else if (huecos == 1) elegirUnaFoto.launch(PickVisualMediaRequest(soloImagenes))
    }

    private fun añadirFotos(nuevas: List<Uri>) {
        if (nuevas.isEmpty() || !::contenedorFotos.isInitialized) return
        val todas = (fotos + nuevas).distinct()
        if (todas.size > MAX_FOTOS) avisar("Solo caben $MAX_FOTOS fotos por ruta: se han añadido las primeras")
        fotos = todas.take(MAX_FOTOS)
        pintarFotos()
    }

    private fun pintarFotos() {
        val dp = resources.displayMetrics.density
        val lado = (88 * dp).toInt()
        contenedorFotos.removeAllViews()
        fotos.forEachIndexed { i, uri ->
            contenedorFotos.addView(ShapeableImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(lado, lado).apply { marginEnd = (8 * dp).toInt() }
                shapeAppearanceModel = ShapeAppearanceModel.builder().setAllCornerSizes(16 * dp).build()
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = "Foto ${i + 1} de ${fotos.size}. Tocar para quitarla"
                setOnClickListener { if (!ocupada) preguntarQuitarFoto(uri) }
                load(uri) { size(lado) }
            })
        }
        scrollFotos.isVisible = fotos.isNotEmpty()
        btnFotos.isEnabled = fotos.size < MAX_FOTOS && !ocupada
        btnFotos.text = if (fotos.size < MAX_FOTOS) "Añadir fotos" else "Máximo de $MAX_FOTOS fotos"
    }

    private fun preguntarQuitarFoto(uri: Uri) {
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Quitar esta foto de la ruta?")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Quitar foto") { _, _ ->
                fotos = fotos - uri
                pintarFotos()
            }
            .show()
    }

    // ---------- Guardar, seguir o descartar ----------

    private fun seguirGrabando() {
        GrabacionRuta.reanudar()
        finish()
    }

    private fun confirmarDescartar() {
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Descartar la ruta?")
            .setMessage("Se perderán los datos grabados en esta salida. Esta acción no se puede deshacer.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Descartar ruta") { _, _ ->
                GrabacionRuta.terminar()
                cerrarCon("Ruta descartada")
            }
            .show()
            .marcarDestructivo()
    }

    private fun guardar() {
        if (ocupada || GrabacionRuta.subiendo) return
        ocupar()
        if (motoResuelta) {
            subirRuta()
            return
        }
        // Sin saber la moto no se guarda a ciegas: sin red la subida tampoco saldría
        prepararMoto {
            when {
                !motoResuelta -> {
                    desocupar()
                    avisar("Hace falta conexión para guardar la ruta. No se pierde: sigue en el móvil.")
                }
                tilMoto.isVisible -> { // acaba de aparecer el campo: que la elija
                    desocupar()
                    avisar("Elige con qué moto has hecho la ruta")
                }
                else -> subirRuta()
            }
        }
    }

    private fun subirRuta() {
        GrabacionRuta.subiendo = true
        val ahora = Date()
        val puntos = GrabacionRuta.listaPuntos
        // Con el dispositivo, la moto la pone el servidor: es la que lo lleva
        val moto = motoElegida.takeIf { GrabacionRuta.origen == Origen.MOVIL }
        val ruta = NuevaRutaRequest(
            nombre = etNombre.text?.toString()?.trim().orEmpty().ifEmpty { nombrePropuesto },
            descripcion = etDescripcion.text?.toString()?.trim().orEmpty(),
            fecha = formatoFecha.format(ahora),
            horaInicio = GrabacionRuta.horaInicio.ifEmpty { formatoHora.format(ahora) },
            horaFin = formatoHora.format(ahora),
            distanciaKm = GrabacionRuta.calcularDistanciaKm(puntos),
            duracionSegundos = GrabacionRuta.segundos,
            duracionTotalSegundos = GrabacionRuta.segundosTotales,
            velocidadMaxima = puntos.maxOfOrNull { it.velocidad } ?: 0.0,
            inclinacionMaxima = inclinacionMaxima(),
            inclinacionMaxIzquierda = GrabacionRuta.maximos.izquierda,
            inclinacionMaxDerecha = GrabacionRuta.maximos.derecha,
            origen = (GrabacionRuta.origen ?: Origen.DISPOSITIVO).name,
            puntos = puntos,
            dispositivoSerie = serieDeLaRuta(GrabacionRuta.origen, GrabacionRuta.serie, ConexionBle.serieConectada),
            motoId = moto
        )
        val sesion = SessionManager(applicationContext)
        RetrofitClient.api.guardarRuta(token, ruta).enqueue(object : Callback<Long> {
            override fun onResponse(call: Call<Long>, response: Response<Long>) {
                GrabacionRuta.subiendo = false
                if (!response.isSuccessful) {
                    falloAlGuardar()
                    return
                }
                moto?.let { sesion.guardarUltimaMotoMovil(it) }
                // Ya está en el servidor: se borra del móvil aunque esta pantalla ya no exista
                GrabacionRuta.terminar()
                if (isFinishing || isDestroyed) return
                val id = response.body()
                if (id == null) cerrarCon("Ruta guardada") else subirFotos(ruta.guardadaComo(id))
            }

            override fun onFailure(call: Call<Long>, t: Throwable) {
                GrabacionRuta.subiendo = false
                falloAlGuardar()
            }
        })
    }

    private fun falloAlGuardar() {
        if (isFinishing || isDestroyed) return
        desocupar()
        avisar("No se pudo guardar la ruta. Revisa tu conexión: no se pierde, sigue en el móvil.")
    }

    /** La ruta ya está guardada: si falla alguna foto, se dice al volver y se puede añadir desde su detalle. */
    private fun subirFotos(ruta: RutaResponse, posicion: Int = 0, falladas: Int = 0) {
        if (isFinishing || isDestroyed) return
        if (posicion == fotos.size) {
            cerrarCon(
                when (falladas) {
                    0 -> "Ruta guardada"
                    1 -> "Ruta guardada, pero no se pudo subir 1 foto"
                    else -> "Ruta guardada, pero no se pudieron subir $falladas fotos"
                },
                ruta
            )
            return
        }
        btnGuardar.text = if (fotos.size == 1) "Subiendo foto…" else "Subiendo foto ${posicion + 1} de ${fotos.size}…"
        SubidaFotos.preparar(this, fotos[posicion]) { parte ->
            if (parte == null) {
                subirFotos(ruta, posicion + 1, falladas + 1)
                return@preparar
            }
            RetrofitClient.api.subirFotoRuta(token, ruta.id, parte).enqueue(object : Callback<FotoRutaResponse> {
                override fun onResponse(call: Call<FotoRutaResponse>, response: Response<FotoRutaResponse>) =
                    subirFotos(ruta, posicion + 1, if (response.isSuccessful) falladas else falladas + 1)

                override fun onFailure(call: Call<FotoRutaResponse>, t: Throwable) =
                    subirFotos(ruta, posicion + 1, falladas + 1)
            })
        }
    }

    private fun cerrarCon(mensaje: String, ruta: RutaResponse? = null) {
        setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_MENSAJE, mensaje).putExtra(EXTRA_RUTA, ruta))
        finish()
    }

    private fun ocupar() {
        ocupada = true
        btnGuardar.text = "Guardando ruta…"
        activarBotones(false)
    }

    private fun desocupar() {
        ocupada = false
        btnGuardar.text = "Guardar ruta"
        activarBotones(true)
        btnFotos.isEnabled = fotos.size < MAX_FOTOS
    }

    private fun activarBotones(activos: Boolean) {
        listOf(btnGuardar, btnSeguir, btnDescartar, btnFotos).forEach { it.isEnabled = activos }
    }

    private fun avisar(texto: String) =
        Snackbar.make(rootView, texto, Snackbar.LENGTH_LONG).setAnchorView(btnGuardar).show()
}

/** La ruta tal y como queda en el servidor, para abrir su detalle sin volver a pedirla. */
private fun NuevaRutaRequest.guardadaComo(id: Long) = RutaResponse(
    id = id,
    nombre = nombre,
    descripcion = descripcion,
    fecha = fecha,
    horaInicio = horaInicio,
    horaFin = horaFin,
    distanciaKm = distanciaKm,
    duracionSegundos = duracionSegundos,
    duracionTotalSegundos = duracionTotalSegundos,
    velocidadMaxima = velocidadMaxima,
    inclinacionMaxima = inclinacionMaxima,
    inclinacionMaxIzquierda = inclinacionMaxIzquierda,
    inclinacionMaxDerecha = inclinacionMaxDerecha,
    origen = origen,
    motoId = motoId
)

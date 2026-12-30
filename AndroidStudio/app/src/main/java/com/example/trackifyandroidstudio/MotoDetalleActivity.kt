package com.example.trackifyandroidstudio

import android.view.ViewGroup
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.appcompat.widget.PopupMenu
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/** Ficha de una moto: sus datos, sus números y su dispositivo Trackify (vincular, calibrar o desvincular). */
class MotoDetalleActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_MOTO_ID = "extra_moto_id"
        const val EXTRA_MENSAJE = "extra_mensaje"

        fun intent(context: Context, motoId: Long): Intent =
            Intent(context, MotoDetalleActivity::class.java).putExtra(EXTRA_MOTO_ID, motoId)
    }

    private var motoId = 0L
    private var moto: MotoResponse? = null
    private lateinit var rootView: View
    private lateinit var btnMas: View
    private lateinit var esqueleto: Esqueleto
    private lateinit var contenido: View
    private lateinit var estado: View
    private lateinit var ivFoto: ImageView
    private lateinit var ivPlaceholder: ImageView
    private lateinit var tvNombre: TextView
    private lateinit var contenedorDatos: LinearLayout
    private lateinit var tvDispositivoNombre: TextView
    private lateinit var tvDispositivoAyuda: TextView
    private lateinit var btnVincular: MaterialButton
    private lateinit var btnCalibrar: MaterialButton
    private lateinit var btnDesvincular: MaterialButton
    private val token by lazy { "Bearer " + (SessionManager(this).obtenerToken() ?: "") }

    private val observadorBle = object : ConexionBle.Observador {
        override fun onEstado(estado: ConexionBle.Estado) {
            conector.pintar(estado)
            pintarDispositivo()
            if (calibrarAlConectar && dispositivoConectado()) {
                calibrarAlConectar = false
                abrirCalibracion()
            }
        }
    }

    /** Ha pulsado Calibrar sin estar conectado: al conectar se abre la calibración. */
    private var calibrarAlConectar = false

    private val conector = ConectorDispositivo(
        this,
        contexto = { this },
        avisar = { texto, accion, alPulsar ->
            Snackbar.make(rootView, texto, Snackbar.LENGTH_LONG)
                .apply { if (accion != null) setAction(accion) { alPulsar?.invoke() } }
                .show()
        },
        alCancelar = { calibrarAlConectar = false }
    )

    // Tras editar o vincular se recarga la moto
    private val abrirPantalla = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK) {
            setResult(Activity.RESULT_OK)
            resultado.data?.getStringExtra(EXTRA_MENSAJE)?.let { Snackbar.make(rootView, it, Snackbar.LENGTH_SHORT).show() }
            cargarMoto()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge() // la foto llega hasta arriba, por detrás de la barra de estado
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_moto_detalle)

        motoId = intent.getLongExtra(EXTRA_MOTO_ID, 0L)
        if (motoId == 0L) {
            finish()
            return
        }

        rootView = findViewById(R.id.rootMotoDetalle)
        prepararBarraFlotante(rootView, findViewById(R.id.scrollMotoDetalle), findViewById(R.id.zonaFoto)) { finish() }
        btnMas = findViewById(R.id.btnMas)
        btnMas.setOnClickListener { abrirMenu() }

        esqueleto = findViewById(R.id.esqueletoMoto)
        contenido = findViewById(R.id.contenidoMoto)
        estado = findViewById(R.id.estadoMoto)
        ivFoto = findViewById(R.id.ivMotoDetalleFoto)
        ivPlaceholder = findViewById(R.id.ivMotoDetallePlaceholder)
        tvNombre = findViewById(R.id.tvMotoDetalleNombre)
        contenedorDatos = findViewById(R.id.contenedorMotoDatos)
        tvDispositivoNombre = findViewById(R.id.tvMotoDispositivoNombre)
        tvDispositivoAyuda = findViewById(R.id.tvMotoDispositivoAyuda)
        btnVincular = findViewById(R.id.btnVincularDispositivo)
        btnCalibrar = findViewById(R.id.btnCalibrarDispositivo)
        btnDesvincular = findViewById(R.id.btnDesvincularDispositivo)

        btnVincular.setOnClickListener {
            moto?.let { abrirPantalla.launch(VincularDispositivoActivity.intent(this, it.id, it.nombre)) }
        }
        btnCalibrar.setOnClickListener {
            if (!ocupadoEnRuta("calibrarlo")) calibrar()
        }
        btnDesvincular.setOnClickListener { if (!ocupadoEnRuta("desvincularlo")) confirmarDesvincular() }

        btnMas.isEnabled = false
        cargarMoto()
    }

    override fun onStart() {
        super.onStart()
        ConexionBle.añadirObservador(observadorBle)
        pintarDispositivo()
    }

    override fun onStop() {
        super.onStop()
        ConexionBle.quitarObservador(observadorBle)
    }

    override fun onDestroy() {
        conector.cerrar()
        super.onDestroy()
    }

    private fun abrirMenu() {
        PopupMenu(this, btnMas).apply {
            inflate(R.menu.menu_moto_detalle)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.accion_editar_moto -> moto?.let {
                        abrirPantalla.launch(MotoFormActivity.intentEditar(this@MotoDetalleActivity, it))
                    }
                    R.id.accion_eliminar_moto -> if (!ocupadoEnRuta("eliminar su moto")) confirmarEliminar()
                }
                true
            }
            show()
        }
    }

    private fun cargarMoto() {
        setCargando(true)
        RetrofitClient.api.obtenerMoto(token, motoId).enqueue(object : Callback<MotoDetalleResponse> {
            override fun onResponse(call: Call<MotoDetalleResponse>, response: Response<MotoDetalleResponse>) {
                if (isFinishing || isDestroyed) return
                setCargando(false)
                val detalle = response.body()
                if (response.isSuccessful && detalle != null) {
                    mostrar(detalle)
                } else if (response.code() == 404) {
                    finish()
                } else {
                    errorAlCargar()
                }
            }

            override fun onFailure(call: Call<MotoDetalleResponse>, t: Throwable) {
                if (isFinishing || isDestroyed) return
                setCargando(false)
                errorAlCargar()
            }
        })
    }

    /** Si ya se veía la moto, se deja y solo se avisa. */
    private fun errorAlCargar() {
        if (contenido.isVisible) {
            errorDeRed("No se pudo actualizar la moto. Revisa tu conexión.") { cargarMoto() }
            return
        }
        estado.pintarEstado(
            R.drawable.ic_cloud_off, "No se pudo cargar la moto",
            "Comprueba tu conexión a internet e inténtalo de nuevo.", "Reintentar"
        ) { cargarMoto() }
    }

    private fun mostrar(detalle: MotoDetalleResponse) {
        Animaciones.mostrar(contenido, true)
        val m = detalle.moto
        moto = m
        btnMas.isEnabled = true
        tituloBarraFlotante(m.nombre)
        tvNombre.text = m.nombre
        findViewById<TextView>(R.id.tvMotoDetalleModelo).apply {
            text = MotoFormato.subtitulo(m)
            isVisible = text.isNotEmpty()
        }
        pintarDatos(m)
        MotoFormato.cargarFoto(ivFoto, ivPlaceholder, m.fotoURL)
        // Sin foto, el hueco es más bajo: no hay nada que enseñar
        findViewById<View>(R.id.zonaFoto).updateLayoutParams {
            height = resources.getDimensionPixelSize(if (m.fotoURL.isNullOrBlank()) R.dimen.moto_sin_foto else R.dimen.moto_con_foto)
        }

        val e = detalle.estadisticas
        findViewById<View>(R.id.tarjetaRecorrido).pintarRecorrido(
            e.distanciaKm,
            listOf(
                FilaRecorrido("Rutas", "Total" to e.rutas.toString()),
                filaTiempo(e.segundos, total = null),
                FilaRecorrido("Velocidad", "Máxima" to Formato.velocidad(e.velocidadMaxima))
            )
        )
        findViewById<View>(R.id.tarjetaInclinacion).pintarInclinacion(e.inclinacionMaxIzquierda, e.inclinacionMaxDerecha)

        // Se mantiene la lista local al día (conectar solo a dispositivos propios)
        m.dispositivoSerie?.let { SessionManager(this).añadirDispositivo(it) }
        pintarDispositivo()
    }

    private fun pintarDispositivo() {
        val m = moto ?: return
        val serie = m.dispositivoSerie
        tvDispositivoNombre.text = serie?.let(ConexionBle::nombreBle)
        tvDispositivoNombre.isVisible = serie != null
        // Sin nombre, la explicación queda a la misma distancia del título que tendría él
        tvDispositivoAyuda.updateLayoutParams<ViewGroup.MarginLayoutParams> {
            topMargin = (resources.displayMetrics.density * if (serie == null) 8 else 2).toInt()
        }
        tvDispositivoAyuda.text = when {
            serie == null -> "Vincula el Trackify instalado en esta moto para grabar con él."
            dispositivoConectado() -> "Conectado. Calíbralo cuando esté fijo en la moto y siempre que lo muevas."
            else -> "Sin conectar. Calíbralo cuando esté fijo en la moto y siempre que lo muevas."
        }
        btnVincular.isVisible = serie == null
        btnCalibrar.isVisible = serie != null
        btnDesvincular.isVisible = serie != null
    }

    /** Ficha de la moto: una fila por dato; los que no ha rellenado no salen. */
    private fun pintarDatos(m: MotoResponse) {
        contenedorDatos.removeAllViews()
        MotoFormato.datos(m).forEach { (etiqueta, valor) ->
            val fila = layoutInflater.inflate(R.layout.item_moto_dato, contenedorDatos, false)
            fila.findViewById<TextView>(R.id.tvDatoEtiqueta).text = etiqueta
            fila.findViewById<TextView>(R.id.tvDatoValor).text = valor
            contenedorDatos.addView(fila)
        }
        findViewById<View>(R.id.tarjetaMotoFicha).isVisible = contenedorDatos.childCount > 0
    }

    // ---------- Dispositivo ----------

    /** El dispositivo de esta moto está en una ruta sin terminar: [accion] la estropearía. */
    private fun ocupadoEnRuta(accion: String): Boolean {
        val serie = moto?.dispositivoSerie ?: return false
        if (!GrabacionRuta.hayRuta || GrabacionRuta.serie != serie) return false
        avisarRutaSinTerminar(this, "Se está usando este dispositivo. Guarda o descarta la ruta antes de $accion.")
        return true
    }

    private fun dispositivoConectado(): Boolean {
        val serie = moto?.dispositivoSerie ?: return false
        return ConexionBle.estaConectado && ConexionBle.serieConectada.equals(serie, ignoreCase = true)
    }

    /** Si no está conectado, primero lo conecta (a este, no a otro de la cuenta). */
    private fun calibrar() {
        val serie = moto?.dispositivoSerie ?: return
        when {
            dispositivoConectado() -> abrirCalibracion()
            // Conectar aquí cortaría la conexión del dispositivo que está grabando
            GrabacionRuta.hayRuta ->
                avisarRutaSinTerminar(this, "Guarda o descarta la ruta antes de conectar este dispositivo.")
            else -> {
                calibrarAlConectar = true
                conector.conectar(serie)
            }
        }
    }

    private fun abrirCalibracion() = startActivity(Intent(this, CalibracionActivity::class.java))

    private fun confirmarDesvincular() {
        val serie = moto?.dispositivoSerie ?: return
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Desvincular ${ConexionBle.nombreBle(serie)}?")
            .setMessage("El dispositivo dejará de estar asociado a tu cuenta y podrá vincularse a otra moto o a otra persona. Tus rutas no se borran.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Desvincular") { _, _ -> desvincular(serie) }
            .show()
            .marcarDestructivo()
    }

    private fun desvincular(serie: String) {
        setCargando(true)
        RetrofitClient.api.desvincularDispositivo(token, serie).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                if (isFinishing || isDestroyed) return
                setCargando(false)
                if (response.isSuccessful) {
                    SessionManager(this@MotoDetalleActivity).quitarDispositivo(serie)
                    if (ConexionBle.serieConectada == serie && !GrabacionRuta.grabando) ConexionBle.desconectar()
                    DispositivosBle.olvidar(this@MotoDetalleActivity, serie)
                    setResult(Activity.RESULT_OK)
                    Snackbar.make(rootView, "Dispositivo desvinculado", Snackbar.LENGTH_SHORT).show()
                    cargarMoto()
                } else {
                    errorDeRed(response.mensajeError() ?: "No se pudo desvincular el dispositivo") { desvincular(serie) }
                }
            }

            override fun onFailure(call: Call<Void>, t: Throwable) {
                if (isFinishing || isDestroyed) return
                setCargando(false)
                errorDeRed("No se pudo desvincular. Revisa tu conexión.") { desvincular(serie) }
            }
        })
    }

    // ---------- Eliminar moto ----------

    private fun confirmarEliminar() {
        val m = moto ?: return
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Eliminar «${m.nombre}»?")
            .setMessage("Se borrará la moto y se liberará su dispositivo. Tus rutas se conservan, pero sin moto asignada.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Eliminar") { _, _ -> eliminar(m) }
            .show()
            .marcarDestructivo()
    }

    private fun eliminar(m: MotoResponse) {
        setCargando(true)
        RetrofitClient.api.eliminarMoto(token, m.id).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                if (isFinishing || isDestroyed) return
                setCargando(false)
                if (response.isSuccessful) {
                    m.dispositivoSerie?.let {
                        SessionManager(this@MotoDetalleActivity).quitarDispositivo(it)
                        DispositivosBle.olvidar(this@MotoDetalleActivity, it)
                    }
                    setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_MENSAJE, "Moto eliminada"))
                    finish()
                } else {
                    errorDeRed(response.mensajeError() ?: "No se pudo eliminar la moto") { eliminar(m) }
                }
            }

            override fun onFailure(call: Call<Void>, t: Throwable) {
                if (isFinishing || isDestroyed) return
                setCargando(false)
                errorDeRed("No se pudo eliminar la moto. Revisa tu conexión.") { eliminar(m) }
            }
        })
    }

    private fun errorDeRed(mensaje: String, reintentar: () -> Unit) {
        Snackbar.make(rootView, mensaje, Snackbar.LENGTH_LONG)
            .setAction("Reintentar") { reintentar() }
            .show()
    }

    private fun setCargando(cargando: Boolean) {
        if (cargando && !contenido.isVisible) {
            estado.isVisible = false
            esqueleto.mostrar()
        } else {
            esqueleto.ocultar()
        }
        btnVincular.isEnabled = !cargando
        btnDesvincular.isEnabled = !cargando
    }
}

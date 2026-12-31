package com.example.trackifyandroidstudio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import coil.load
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.shape.ShapeAppearanceModel
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.R as M

/**
 * Publicar una ruta en la comunidad. La vista previa la hace el servidor con lo mismo que recibirán los demás, no la app con los
 * datos de la ruta. A quien no ha entrado en la comunidad le lleva antes a entrar. Devuelve RESULT_OK si se publica.
 */
class PublicarRutaActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_RUTA_ID = "extra_ruta_id"

        fun intent(context: Context, rutaId: Long): Intent =
            Intent(context, PublicarRutaActivity::class.java).putExtra(EXTRA_RUTA_ID, rutaId)
    }

    private val rutaId by lazy { intent.getLongExtra(EXTRA_RUTA_ID, -1L) }
    private var publicando = false

    private lateinit var mapa: MapaRuta
    private lateinit var esqueleto: Esqueleto
    private lateinit var btnPublicar: MaterialButton
    private lateinit var switchInclinacion: MaterialSwitch

    private val entrar = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) cargar() else finish()
    }
    private val ocultarSitio = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) cargar()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapaRutaHelper.inicializar(this) // antes de inflar el MapView
        setContentView(R.layout.activity_publicar_ruta)
        prepararFormulario { if (!publicando) finish() }
        esqueleto = findViewById(R.id.esqueletoPublicar)
        btnPublicar = findViewById(R.id.btnPublicar)
        switchInclinacion = findViewById(R.id.switchInclinacion)
        mapa = MapaRuta(findViewById(R.id.mapaPublicar), this, interactivo = false)

        switchInclinacion.isChecked = Ajustes.ensenarInclinacion(this)
        findViewById<View>(R.id.rowInclinacion).setOnClickListener { switchInclinacion.toggle() }
        findViewById<View>(R.id.btnAnadirCasa).setOnClickListener {
            ocultarSitio.launch(SitioOcultoActivity.intent(this, primero = true))
        }
        btnPublicar.setOnClickListener { publicar() }
        cargar()
    }

    /** Hasta que no se ve cómo quedará no se puede publicar. */
    private fun cargar() {
        findViewById<View>(R.id.vacioPublicar).isVisible = false
        findViewById<View>(R.id.contenidoPublicar).isVisible = false
        btnPublicar.isVisible = false
        esqueleto.mostrar()
        RetrofitClient.comunidad.estado().responder(this, ::falloAlCargar) { estado ->
            when {
                estado == null -> falloAlCargar("Inténtalo de nuevo.")
                estado.suspendido -> falloAlCargar("Tu cuenta está suspendida en la comunidad.")
                estado.activo -> {
                    Comunidad.guardar(this, estado)
                    cargarVistaPrevia()
                }
                else -> {
                    esqueleto.ocultar()
                    entrar.launch(EntrarComunidadActivity.intent(this, estado))
                }
            }
        }
    }

    private fun cargarVistaPrevia() =
        RetrofitClient.comunidad.vistaPrevia(rutaId).responder(this, ::falloAlCargar) { vista ->
            if (vista == null) falloAlCargar("Inténtalo de nuevo.") else pintar(vista)
        }

    private fun falloAlCargar(motivo: String) {
        esqueleto.ocultar()
        findViewById<View>(R.id.vacioPublicar)
            .pintarEstado(R.drawable.ic_cloud_off, "No se pudo preparar la ruta", motivo, "Reintentar", ::cargar)
    }

    private fun pintar(vista: VistaPrevia) {
        val ruta = vista.publicacion
        esqueleto.ocultar()
        findViewById<View>(R.id.contenidoPublicar).isVisible = true
        btnPublicar.isVisible = true
        pintarBoton()

        val tramos = tramosPublicos(ruta.trazada)
        findViewById<View>(R.id.zonaMapaPublicar).isVisible = tramos.isNotEmpty()
        mapa.pintarTramos(tramos, margenDp = 32)
        findViewById<TextView>(R.id.tvComoSeVe).text = when {
            tramos.isEmpty() -> "Se publica sin mapa: la ruta no tiene GPS o queda casi toda oculta."
            vista.ocultaAlgo -> "Así la verán los demás, sin lo que pasa cerca de tus sitios ocultos."
            else -> "Así la verán los demás."
        }
        findViewById<View>(R.id.avisoSinSitios).isVisible = !vista.tieneSitiosOcultos && tramos.isNotEmpty()

        findViewById<TextView>(R.id.tvPublicarNombre).text = ruta.nombre
        findViewById<TextView>(R.id.tvPublicarDatos).text =
            listOfNotNull(Formato.fecha(ruta.fecha), ruta.moto?.takeIf { it.isNotBlank() }, "${ruta.km} km").joinToString(" · ")
        findViewById<TextView>(R.id.tvPublicarDescripcion).apply {
            text = ruta.descripcion
            isVisible = !ruta.descripcion.isNullOrBlank()
        }
        pintarFotos(ruta.fotos)

        val izquierda = ruta.inclinacionIzquierda ?: 0.0
        val derecha = ruta.inclinacionDerecha ?: 0.0
        findViewById<View>(R.id.tarjetaInclinacionPublicar).isVisible = izquierda > 0 || derecha > 0
        findViewById<TextView>(R.id.tvPublicarInclinacion).text =
            "Izquierda ${Formato.maxima(izquierda)}, derecha ${Formato.maxima(derecha)}. No se verá en qué curva fue"
    }

    private fun pintarFotos(fotos: List<FotoPublica>) {
        findViewById<View>(R.id.scrollFotosPublicar).isVisible = fotos.isNotEmpty()
        findViewById<View>(R.id.tvRevisaFotos).isVisible = fotos.isNotEmpty()
        val lado = (96 * resources.displayMetrics.density).toInt()
        val hueco = (8 * resources.displayMetrics.density).toInt()
        findViewById<LinearLayout>(R.id.fotosPublicar).apply {
            removeAllViews()
            fotos.forEachIndexed { i, foto ->
                addView(ShapeableImageView(this@PublicarRutaActivity).apply {
                    shapeAppearanceModel = ShapeAppearanceModel
                        .builder(context, R.style.ShapeAppearance_Trackify_Miniatura, 0).build()
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setBackgroundColor(MaterialColors.getColor(this, M.attr.colorSurfaceContainer))
                    contentDescription = "Foto ${i + 1} de ${fotos.size}"
                    load(foto.miniatura ?: foto.url) { crossfade(true) }
                }, LinearLayout.LayoutParams(lado, lado).apply { marginEnd = hueco })
            }
        }
    }

    private fun pintarBoton() {
        btnPublicar.isEnabled = !publicando
        btnPublicar.text = if (publicando) "Publicando…" else "Publicar ruta"
    }

    private fun publicar() {
        val ensenar = switchInclinacion.isChecked
        publicando = true
        pintarBoton()
        RetrofitClient.comunidad.publicar(rutaId, Publicar(ensenar)).responder(this, alFallar = { motivo ->
            publicando = false
            pintarBoton()
            Snackbar.make(btnPublicar, motivo, Snackbar.LENGTH_LONG).setAnchorView(btnPublicar).show()
        }) {
            Ajustes.guardarEnsenarInclinacion(this, ensenar)
            Comunidad.feedViejo = true
            setResult(RESULT_OK)
            finish()
        }
    }
}

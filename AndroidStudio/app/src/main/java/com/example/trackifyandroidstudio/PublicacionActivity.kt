package com.example.trackifyandroidstudio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import coil.load
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.shape.ShapeAppearanceModel
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.R as M

/** Una ruta publicada, con su mapa y sus fotos en grande. Ni velocidad ni tiempo ni curvas: no llegan del servidor. */
class PublicacionActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_ID = "extra_id"

        fun intent(context: Context, id: Long): Intent = Intent(context, PublicacionActivity::class.java).putExtra(EXTRA_ID, id)
    }

    private val id by lazy { intent.getLongExtra(EXTRA_ID, -1L) }
    private var publicacion: PublicacionVista? = null

    private lateinit var rootView: View
    private lateinit var mapa: MapaRuta
    private lateinit var esqueleto: Esqueleto
    private lateinit var estado: View
    private lateinit var btnMas: View
    private lateinit var btnMeGusta: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapaRutaHelper.inicializar(this) // antes de inflar el MapView
        setContentView(R.layout.activity_publicacion)
        prepararPantalla(findViewById(R.id.contenidoPantalla))
        rootView = findViewById(R.id.rootPublicacion)
        esqueleto = findViewById(R.id.esqueletoPublicacion)
        estado = findViewById(R.id.estadoPublicacion)
        btnMas = findViewById(R.id.btnMas)
        btnMeGusta = findViewById(R.id.btnMeGusta)
        mapa = MapaRuta(findViewById(R.id.mapaPublicacion), this, interactivo = false)

        btnMas.setOnClickListener { boton -> publicacion?.let { menuPublicacion(this, boton, it, ::avisarAlCerrar, ::finish) } }
        btnMeGusta.setOnClickListener {
            publicacion?.let { p -> Comunidad.tocarMeGusta(p, ::avisar) { if (!isDestroyed) pintarMeGusta(it) } }
        }
        findViewById<View>(R.id.btnQuienes).setOnClickListener { startActivity(ListaMoterosActivity.meGusta(this, id)) }
        cargar()
    }

    private fun cargar() {
        estado.isVisible = false
        esqueleto.mostrar()
        RetrofitClient.comunidad.publicacion(id).responder(this, ::fallo) { p ->
            if (p == null) return@responder fallo("Inténtalo de nuevo.")
            Comunidad.recibir(listOf(p))
            esqueleto.ocultar()
            pintar(p)
        }
    }

    private fun fallo(motivo: String) {
        esqueleto.ocultar()
        if (motivo == NO_DISPONIBLE) {
            Comunidad.feedViejo = true
            estado.pintarEstado(
                R.drawable.ic_routes, "Esta ruta ya no está disponible", "Puede que la hayan dejado de publicar.", "Volver", ::finish
            )
        } else estado.pintarEstado(R.drawable.ic_cloud_off, "No se pudo cargar la ruta", motivo, "Reintentar", ::cargar)
    }

    private fun pintar(p: PublicacionVista) {
        val mia = p.autor.relacion == Relacion.YO
        findViewById<View>(R.id.scrollPublicacion).isVisible = true
        btnMas.visibility = if (mia) View.INVISIBLE else View.VISIBLE
        findViewById<View>(R.id.filaAutor).pintarAutor(p.autor) { startActivity(PerfilMoteroActivity.intent(this, p.autor.nombreUsuario)) }

        val tramos = tramosPublicos(p.trazada)
        findViewById<View>(R.id.zonaMapaPublicacion).isVisible = tramos.isNotEmpty()
        mapa.pintarTramos(tramos, margenDp = 32)

        findViewById<TextView>(R.id.tvPublicacionNombre).text = p.nombre
        findViewById<TextView>(R.id.tvPublicacionDatos).text = "${p.diaYMoto()} · ${Formato.miles(p.km)} km"
        findViewById<TextView>(R.id.tvPublicacionDescripcion).apply {
            text = p.descripcion
            isVisible = !p.descripcion.isNullOrBlank()
        }
        pintarFotos(p.fotos)
        findViewById<View>(R.id.tarjetaInclinacion).apply {
            isVisible = p.inclinaciones() != null
            pintarInclinacion(p.inclinacionIzquierda ?: 0.0, p.inclinacionDerecha ?: 0.0)
        }
        pintarMeGusta(p)
    }

    private fun pintarMeGusta(p: PublicacionVista) {
        publicacion = p
        btnMeGusta.pintarMeGusta(p)
        findViewById<View>(R.id.btnQuienes).isVisible = p.autor.relacion == Relacion.YO && p.meGusta > 0
    }

    private fun pintarFotos(fotos: List<FotoPublica>) {
        findViewById<View>(R.id.scrollFotosPublicacion).isVisible = fotos.isNotEmpty()
        val lado = (200 * resources.displayMetrics.density).toInt()
        val hueco = (8 * resources.displayMetrics.density).toInt()
        findViewById<LinearLayout>(R.id.fotosPublicacion).apply {
            removeAllViews()
            fotos.forEachIndexed { i, foto ->
                addView(ShapeableImageView(this@PublicacionActivity).apply {
                    shapeAppearanceModel = ShapeAppearanceModel
                        .builder(context, R.style.ShapeAppearance_Trackify_Miniatura, 0).build()
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setBackgroundColor(MaterialColors.getColor(this, M.attr.colorSurfaceContainer))
                    contentDescription = "Foto ${i + 1} de ${fotos.size}"
                    load(foto.url) { crossfade(true) }
                    setOnClickListener { startActivity(VisorFotosActivity.soloVer(context, fotos.map { it.url }, i)) }
                }, LinearLayout.LayoutParams(lado, lado).apply { marginEnd = hueco })
            }
        }
    }

    /** Un Snackbar se iría con la pantalla. */
    private fun avisarAlCerrar(texto: String) = Toast.makeText(applicationContext, texto, Toast.LENGTH_LONG).show()

    private fun avisar(texto: String) {
        if (!isDestroyed) Snackbar.make(rootView, texto, Snackbar.LENGTH_LONG).show()
    }
}

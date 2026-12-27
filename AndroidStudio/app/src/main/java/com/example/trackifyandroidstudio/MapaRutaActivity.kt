package com.example.trackifyandroidstudio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import com.google.android.material.progressindicator.CircularProgressIndicator
import org.maplibre.android.maps.MapView
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/**
 * Mapa de una ruta a pantalla completa, para moverlo y hacer zoom con comodidad.
 * Se abre desde la vista previa del mapa en RutaDetalleActivity.
 */
class MapaRutaActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_RUTA_ID = "extra_ruta_id"
        private const val EXTRA_RUTA_NOMBRE = "extra_ruta_nombre"

        fun intent(context: Context, rutaId: Long, nombre: String): Intent =
            Intent(context, MapaRutaActivity::class.java)
                .putExtra(EXTRA_RUTA_ID, rutaId)
                .putExtra(EXTRA_RUTA_NOMBRE, nombre)
    }

    private lateinit var mapa: MapaRuta
    private lateinit var progress: CircularProgressIndicator
    private lateinit var layoutVacio: View
    private lateinit var btnCentrar: View
    private lateinit var cardLeyenda: View

    private var rutaId = -1L
    private var puntos: List<PuntoResponse> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge() // el mapa se dibuja también detrás de las barras del sistema
        super.onCreate(savedInstanceState)
        MapaRutaHelper.inicializar(this) // antes de inflar el MapView
        setContentView(R.layout.activity_mapa_ruta)

        rutaId = intent.getLongExtra(EXTRA_RUTA_ID, -1L)
        if (rutaId == -1L) {
            finish()
            return
        }

        progress = findViewById(R.id.progressMapaCompleto)
        layoutVacio = findViewById(R.id.layoutMapaCompletoVacio)
        btnCentrar = findViewById(R.id.btnCentrarRuta)
        cardLeyenda = findViewById(R.id.cardLeyendaMapa)

        val vistaMapa = findViewById<MapView>(R.id.mapaCompleto)
        vistaMapa.contentDescription = "Mapa de ${intent.getStringExtra(EXTRA_RUTA_NOMBRE).orEmpty()}"
        findViewById<View>(R.id.btnVolverMapa).setOnClickListener { finish() }

        aplicarInsets()

        val panelInferior = findViewById<View>(R.id.panelInferiorMapa)
        mapa = MapaRuta(vistaMapa, this, interactivo = true) {
            // De la leyenda para abajo, con algo de aire
            vistaMapa.height - panelInferior.top - cardLeyenda.top + (24 * resources.displayMetrics.density).toInt()
        }
        btnCentrar.setOnClickListener { mapa.centrarEnRuta(puntos) }

        cargarTrazada()
    }

    /** La barra de arriba y los controles de abajo no se meten bajo las barras del sistema. */
    private fun aplicarInsets() {
        val barraSuperior = findViewById<View>(R.id.btnVolverMapa)
        val margenSuperior = (barraSuperior.layoutParams as ViewGroup.MarginLayoutParams).topMargin
        ViewCompat.setOnApplyWindowInsetsListener(barraSuperior) { view, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updateLayoutParams<ViewGroup.MarginLayoutParams> { topMargin = margenSuperior + barras.top }
            insets
        }

        val panelInferior = findViewById<View>(R.id.panelInferiorMapa)
        val paddingInferior = panelInferior.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(panelInferior) { view, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(bottom = paddingInferior + barras.bottom)
            insets
        }
    }

    private fun cargarTrazada() {
        val token = SessionManager(this).obtenerToken() ?: ""
        progress.visibility = View.VISIBLE
        layoutVacio.visibility = View.GONE
        findViewById<View>(R.id.tvAtribucionCompleto).isVisible = true
        btnCentrar.isVisible = false

        RetrofitClient.api.obtenerPuntosRuta("Bearer $token", rutaId)
            .enqueue(object : Callback<List<PuntoResponse>> {
                override fun onResponse(call: Call<List<PuntoResponse>>, response: Response<List<PuntoResponse>>) {
                    if (isFinishing || isDestroyed) return
                    progress.visibility = View.GONE
                    val recibidos = response.body()
                    if (!response.isSuccessful || recibidos == null) {
                        mostrarVacio("No se pudo cargar el mapa", reintentar = true)
                        return
                    }
                    puntos = MapaRutaHelper.puntosValidos(recibidos)
                    if (puntos.isEmpty()) {
                        mostrarVacio("Esta ruta no tiene datos GPS", reintentar = false)
                        return
                    }
                    cardLeyenda.visibility = View.VISIBLE
                    btnCentrar.isVisible = true
                    mapa.pintarTrazada(recibidos)
                }

                override fun onFailure(call: Call<List<PuntoResponse>>, t: Throwable) {
                    if (isFinishing || isDestroyed) return
                    progress.visibility = View.GONE
                    mostrarVacio("No se pudo cargar el mapa", reintentar = true)
                }
            })
    }

    private fun mostrarVacio(mensaje: String, reintentar: Boolean) {
        cardLeyenda.visibility = View.GONE
        findViewById<View>(R.id.tvAtribucionCompleto).isVisible = false // no se ve ningún mapa
        if (reintentar) {
            layoutVacio.pintarEstado(R.drawable.ic_cloud_off, mensaje, "Comprueba tu conexión a internet.", "Reintentar") { cargarTrazada() }
        } else {
            layoutVacio.pintarEstado(R.drawable.ic_routes, mensaje, "No hay recorrido que dibujar.", "Volver") { finish() }
        }
    }
}

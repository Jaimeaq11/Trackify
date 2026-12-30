package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import coil.load
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/** Fotos de una ruta a pantalla completa: deslizar para pasar, ampliar, y eliminar la que se ve. */
class VisorFotosActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_RUTA_ID = "extra_ruta_id"
        private const val EXTRA_FOTOS = "extra_fotos"
        private const val EXTRA_POSICION = "extra_posicion"
        private const val SOLO_VER = -2L

        /** Fotos de la ruta de otro: sin la papelera. */
        fun soloVer(context: Context, urls: List<String>, posicion: Int): Intent =
            intent(context, SOLO_VER, urls.mapIndexed { i, url -> FotoRutaResponse(i.toLong(), url) }, posicion)

        /** Devuelve RESULT_OK si se ha eliminado alguna. */
        fun intent(context: Context, rutaId: Long, fotos: List<FotoRutaResponse>, posicion: Int): Intent =
            Intent(context, VisorFotosActivity::class.java)
                .putExtra(EXTRA_RUTA_ID, rutaId)
                .putExtra(EXTRA_FOTOS, ArrayList(fotos))
                .putExtra(EXTRA_POSICION, posicion)
    }

    private lateinit var rootView: View
    private lateinit var barra: View
    private lateinit var paginas: ViewPager2
    private lateinit var tvPosicion: TextView
    private lateinit var btnEliminar: MaterialButton
    private lateinit var progress: View

    private var rutaId = -1L
    private val fotos = ArrayList<FotoRutaResponse>()
    private var eliminadas = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // Fondo negro en los dos temas: los iconos del sistema van siempre en blanco
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_visor_fotos)

        rutaId = intent.getLongExtra(EXTRA_RUTA_ID, -1L)
        @Suppress("DEPRECATION", "UNCHECKED_CAST")
        val recibidas = (savedInstanceState?.getSerializable(EXTRA_FOTOS) ?: intent.getSerializableExtra(EXTRA_FOTOS))
            as? ArrayList<FotoRutaResponse>
        if (rutaId == -1L || recibidas.isNullOrEmpty()) {
            finish()
            return
        }
        fotos.addAll(recibidas)
        // Al girar la pantalla, lo ya eliminado sigue contando
        if (savedInstanceState?.getBoolean(EXTRA_RUTA_ID) == true) marcarEliminada()

        rootView = findViewById(R.id.rootVisor)
        barra = findViewById(R.id.barraVisor)
        paginas = findViewById(R.id.paginasFotos)
        tvPosicion = findViewById(R.id.tvPosicionFoto)
        btnEliminar = findViewById(R.id.btnEliminarFoto)
        progress = findViewById(R.id.progressEliminarFoto)

        ViewCompat.setOnApplyWindowInsetsListener(barra) { vista, insets ->
            val barras = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            vista.updatePadding(left = barras.left, top = barras.top, right = barras.right)
            insets
        }

        findViewById<MaterialButton>(R.id.btnVolverVisor).setOnClickListener { finish() }
        btnEliminar.isVisible = rutaId != SOLO_VER
        btnEliminar.setOnClickListener { confirmarEliminar(fotos[paginas.currentItem]) }

        paginas.adapter = FotosAdapter()
        if (savedInstanceState == null) paginas.setCurrentItem(intent.getIntExtra(EXTRA_POSICION, 0), false)
        paginas.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = pintarPosicion()
        })
        pintarPosicion()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putSerializable(EXTRA_FOTOS, fotos)
        outState.putBoolean(EXTRA_RUTA_ID, eliminadas)
    }

    private fun pintarPosicion() {
        tvPosicion.text = if (fotos.size > 1) "${paginas.currentItem + 1} de ${fotos.size}" else "Foto"
    }

    private fun marcarEliminada() {
        eliminadas = true
        setResult(Activity.RESULT_OK)
    }

    private fun confirmarEliminar(foto: FotoRutaResponse) {
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Eliminar esta foto?")
            .setMessage("La foto se borrará de la ruta. Esta acción no se puede deshacer.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Eliminar") { _, _ -> eliminar(foto) }
            .show()
            .marcarDestructivo()
    }

    private fun eliminar(foto: FotoRutaResponse) {
        val token = "Bearer ${SessionManager(this).obtenerToken().orEmpty()}"
        setEliminando(true)
        RetrofitClient.api.eliminarFotoRuta(token, rutaId, foto.id).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                if (isFinishing || isDestroyed) return
                setEliminando(false)
                if (response.isSuccessful) quitar(foto) else avisarError(foto, "No se pudo eliminar la foto")
            }

            override fun onFailure(call: Call<Void>, t: Throwable) {
                if (isFinishing || isDestroyed) return
                setEliminando(false)
                avisarError(foto, "No se pudo eliminar la foto. Revisa tu conexión.")
            }
        })
    }

    private fun quitar(foto: FotoRutaResponse) {
        marcarEliminada()
        val posicion = fotos.indexOfFirst { it.id == foto.id }
        if (posicion == -1) return
        fotos.removeAt(posicion)
        if (fotos.isEmpty()) {
            finish()
            return
        }
        paginas.adapter?.notifyItemRemoved(posicion)
        paginas.post { pintarPosicion() } // la página actual cambia al recolocarse
        Snackbar.make(rootView, "Foto eliminada", Snackbar.LENGTH_SHORT).show()
    }

    private fun avisarError(foto: FotoRutaResponse, mensaje: String) {
        Snackbar.make(rootView, mensaje, Snackbar.LENGTH_LONG)
            .setAction("Reintentar") { eliminar(foto) }
            .show()
    }

    private fun setEliminando(eliminando: Boolean) {
        btnEliminar.isEnabled = !eliminando
        progress.isVisible = eliminando
    }

    private inner class FotosAdapter : RecyclerView.Adapter<PaginaFoto>() {
        override fun getItemCount() = fotos.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            PaginaFoto(LayoutInflater.from(parent.context).inflate(R.layout.item_foto_visor, parent, false))

        override fun onBindViewHolder(holder: PaginaFoto, position: Int) = holder.pintar(fotos[position])
    }

    private inner class PaginaFoto(vista: View) : RecyclerView.ViewHolder(vista) {
        private val imagen: FotoZoom = vista.findViewById(R.id.fotoVisor)
        private val cargando: View = vista.findViewById(R.id.progressFotoVisor)
        private val error: View = vista.findViewById(R.id.layoutErrorFotoVisor)

        fun pintar(foto: FotoRutaResponse) {
            // Un toque esconde la barra para ver la foto limpia
            imagen.setOnClickListener { barra.isVisible = !barra.isVisible }
            vistaReintentar().setOnClickListener { pintar(foto) }
            imagen.load(foto.url) {
                listener(
                    onStart = { estado(carga = true) },
                    onSuccess = { _, _ -> estado() },
                    onError = { _, _ -> estado(fallo = true) }
                )
            }
        }

        private fun vistaReintentar() = error.findViewById<View>(R.id.btnReintentarFotoVisor)

        private fun estado(carga: Boolean = false, fallo: Boolean = false) {
            cargando.isVisible = carga
            error.isVisible = fallo
        }
    }
}

package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.card.MaterialCardView
import com.google.android.material.snackbar.Snackbar
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class PerfilFragment : Fragment(R.layout.fragment_perfil) {

    private lateinit var sessionManager: SessionManager
    private lateinit var rootView: View
    private lateinit var tvIniciales: TextView
    private lateinit var ivAvatar: ImageView
    private lateinit var tvNombre: TextView
    private lateinit var tvEmail: TextView
    private lateinit var tvPais: TextView
    private lateinit var tvBio: TextView
    private lateinit var tvStatRutas: TextView
    private lateinit var tvStatDistancia: TextView
    private lateinit var tvStatTiempo: TextView
    private lateinit var tvStatInclinacion: TextView
    private lateinit var tvStatLados: TextView
    private lateinit var tvStatVelocidad: TextView

    private val editarPerfilLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK && isAdded) {
            refrescarDatosEnPantalla()
            Snackbar.make(rootView, "Perfil actualizado", Snackbar.LENGTH_SHORT).show()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sessionManager = SessionManager(requireContext())

        rootView = view.findViewById(R.id.rootPerfil)
        tvIniciales = view.findViewById(R.id.tvInicialesPiloto)
        ivAvatar = view.findViewById(R.id.ivAvatarPerfil)
        tvNombre = view.findViewById(R.id.tvNombrePiloto)
        tvEmail = view.findViewById(R.id.tvEmailPiloto)
        tvPais = view.findViewById(R.id.tvPaisPiloto)
        tvBio = view.findViewById(R.id.tvBioPiloto)
        tvStatRutas = view.findViewById(R.id.tvStatRutas)
        tvStatDistancia = view.findViewById(R.id.tvStatDistancia)
        tvStatTiempo = view.findViewById(R.id.tvStatTiempo)
        tvStatInclinacion = view.findViewById(R.id.tvStatInclinacion)
        tvStatLados = view.findViewById(R.id.tvStatLados)
        tvStatVelocidad = view.findViewById(R.id.tvStatVelocidad)

        refrescarDatosEnPantalla()
        cargarEstadisticas()

        // En la toolbar: ✏️ (igual que tocar el avatar) → Editar perfil; ⚙️ → Ajustes
        view.findViewById<MaterialToolbar>(R.id.topAppBarPerfil).setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.accion_editar_perfil -> abrirEditarPerfil()
                R.id.accion_ajustes -> startActivity(Intent(requireContext(), AjustesActivity::class.java))
                else -> return@setOnMenuItemClickListener false
            }
            true
        }
        view.findViewById<MaterialCardView>(R.id.cardAvatarPerfil).setOnClickListener { abrirEditarPerfil() }

        view.findViewById<MaterialCardView>(R.id.rowMisMotos).setOnClickListener {
            startActivity(Intent(requireContext(), MotosActivity::class.java))
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && isAdded) {
            refrescarDatosEnPantalla()
            cargarEstadisticas() // por si se ha guardado o borrado alguna ruta
        }
    }

    private fun abrirEditarPerfil() {
        editarPerfilLauncher.launch(Intent(requireContext(), EditarPerfilActivity::class.java))
    }

    // ---------- Estadísticas ----------

    /** Se calculan en el móvil a partir del listado de rutas (no hace falta endpoint nuevo). */
    private fun cargarEstadisticas() {
        val token = sessionManager.obtenerToken() ?: return
        RetrofitClient.api.obtenerMisRutas("Bearer $token").enqueue(object : Callback<List<RutaResponse>> {
            override fun onResponse(call: Call<List<RutaResponse>>, response: Response<List<RutaResponse>>) {
                if (!isAdded) return
                val rutas = response.body()
                if (response.isSuccessful && rutas != null) mostrarEstadisticas(rutas) else errorEstadisticas()
            }

            override fun onFailure(call: Call<List<RutaResponse>>, t: Throwable) {
                if (isAdded) errorEstadisticas()
            }
        })
    }

    private fun mostrarEstadisticas(rutas: List<RutaResponse>) {
        // Las cifras cuentan desde 0 (solo cuando cambian, no en cada visita a la pestaña)
        Animaciones.contar(tvStatRutas, rutas.size.toDouble()) { it.toInt().toString() }
        Animaciones.contar(tvStatDistancia, rutas.sumOf { it.distanciaKm }) { Formato.distancia(it) }
        Animaciones.contar(tvStatTiempo, rutas.sumOf { it.duracionSegundos }.toDouble()) { formatoTiempoTotal(it.toLong()) }
        Animaciones.contar(tvStatInclinacion, rutas.maxOfOrNull { it.inclinacionMaxima } ?: 0.0) { Formato.inclinacion(it) }
        tvStatLados.text = Formato.lados(
            rutas.maxOfOrNull { it.inclinacionMaxIzquierda } ?: 0.0,
            rutas.maxOfOrNull { it.inclinacionMaxDerecha } ?: 0.0
        )

        val velMax = rutas.maxOfOrNull { it.velocidadMaxima } ?: 0.0
        tvStatVelocidad.visibility = if (velMax > 0) View.VISIBLE else View.GONE
        tvStatVelocidad.text = "Velocidad máxima registrada: ${Formato.velocidad(velMax)}"
    }

    /** Si ya había datos se dejan; si no, se avisa debajo en vez de fallar en silencio. */
    private fun errorEstadisticas() {
        if (tvStatRutas.text != "—") return
        tvStatVelocidad.visibility = View.VISIBLE
        tvStatVelocidad.text = "No se pudieron cargar las estadísticas"
    }

    /** 34800 s → "9 h 40 min"; 1500 s → "25 min" */
    private fun formatoTiempoTotal(segundos: Long): String {
        val h = segundos / 3600
        val m = (segundos % 3600) / 60
        return if (h > 0) "$h h $m min" else "$m min"
    }

    private fun refrescarDatosEnPantalla() {
        val ctx = context ?: return
        val nombre = sessionManager.obtenerNombre()
        val email = sessionManager.obtenerEmail()
        val pais = sessionManager.obtenerPais()
        val bio = sessionManager.obtenerBiografia()
        val fotoUri = sessionManager.obtenerFotoUri()

        tvNombre.text = nombre.ifBlank { "Piloto sin nombre" }
        tvEmail.text = email

        tvPais.text = pais
        tvPais.visibility = if (pais.isBlank()) View.GONE else View.VISIBLE

        if (bio.isBlank()) {
            tvBio.text = "Aún no has añadido una descripción."
            tvBio.setTextColor(ContextCompat.getColor(ctx, R.color.md_theme_onSurfaceVariant))
        } else {
            tvBio.text = bio
            tvBio.setTextColor(ContextCompat.getColor(ctx, R.color.md_theme_onSurface))
        }

        if (fotoUri.isNotEmpty()) {
            ivAvatar.visibility = View.VISIBLE
            tvIniciales.visibility = View.GONE
            FotoPerfilHelper.cargarEn(ivAvatar, fotoUri) { mostrarIniciales(nombre, email) }
        } else {
            mostrarIniciales(nombre, email)
        }
    }

    private fun mostrarIniciales(nombre: String, email: String) {
        ivAvatar.visibility = View.GONE
        tvIniciales.visibility = View.VISIBLE
        val base = nombre.ifBlank { email }
        tvIniciales.text = base.trim().firstOrNull()?.uppercase() ?: "P"
    }
}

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

class PerfilFragment : Fragment(R.layout.fragment_perfil) {

    private lateinit var sessionManager: SessionManager
    private lateinit var rootView: View
    private lateinit var tvIniciales: TextView
    private lateinit var ivAvatar: ImageView
    private lateinit var tvNombre: TextView
    private lateinit var tvEmail: TextView
    private lateinit var tvPais: TextView
    private lateinit var tvBio: TextView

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

        refrescarDatosEnPantalla()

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
        }
    }

    private fun abrirEditarPerfil() {
        editarPerfilLauncher.launch(Intent(requireContext(), EditarPerfilActivity::class.java))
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

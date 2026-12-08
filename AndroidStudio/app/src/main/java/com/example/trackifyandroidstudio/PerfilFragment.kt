package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.DialogInterface
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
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
    private lateinit var tvEstadoCalibracion: TextView
    private lateinit var rowCalibrar: MaterialCardView
    private lateinit var layoutFilaCalibrar: View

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
        tvEstadoCalibracion = view.findViewById(R.id.tvEstadoCalibracionPerfil)
        rowCalibrar = view.findViewById(R.id.rowCalibrarSensor)
        layoutFilaCalibrar = view.findViewById(R.id.layoutFilaCalibrar)

        refrescarDatosEnPantalla()
        actualizarEstadoCalibracion()

        // ✏️ en la toolbar y tocar el avatar → Editar perfil (pantalla completa)
        view.findViewById<MaterialToolbar>(R.id.topAppBarPerfil).setOnMenuItemClickListener { item ->
            if (item.itemId == R.id.accion_editar_perfil) {
                abrirEditarPerfil()
                true
            } else {
                false
            }
        }
        view.findViewById<MaterialCardView>(R.id.cardAvatarPerfil).setOnClickListener { abrirEditarPerfil() }

        rowCalibrar.setOnClickListener {
            startActivity(Intent(requireContext(), CalibracionActivity::class.java))
        }

        view.findViewById<MaterialCardView>(R.id.rowCerrarSesion).setOnClickListener {
            confirmarCerrarSesion()
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && isAdded) {
            refrescarDatosEnPantalla()
            actualizarEstadoCalibracion()
        }
    }

    private fun abrirEditarPerfil() {
        editarPerfilLauncher.launch(Intent(requireContext(), EditarPerfilActivity::class.java))
    }

    private fun confirmarCerrarSesion() {
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("¿Cerrar sesión?")
            .setMessage("Tendrás que volver a iniciar sesión para registrar y ver tus rutas.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Cerrar sesión") { _, _ ->
                sessionManager.cerrarSesion()
                val intent = Intent(requireContext(), LoginActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                requireActivity().finish()
            }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE)
                .setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_error))
        }
        dialog.show()
    }

    private fun obtenerTelemetriaFragment(): TelemetriaFragment? {
        return activity?.supportFragmentManager?.findFragmentByTag("TELEMETRIA") as? TelemetriaFragment
    }

    /** Sin dispositivo la fila se muestra deshabilitada, explicando el motivo. */
    private fun actualizarEstadoCalibracion() {
        val ctx = context ?: return
        val conectado = obtenerTelemetriaFragment()?.estaConectadoESP32() == true
        rowCalibrar.isEnabled = conectado
        layoutFilaCalibrar.alpha = if (conectado) 1f else 0.6f
        if (conectado) {
            tvEstadoCalibracion.text = "Ajusta el punto cero al instalar el dispositivo en la moto"
            tvEstadoCalibracion.setTextColor(ContextCompat.getColor(ctx, R.color.md_theme_onSurfaceVariant))
        } else {
            tvEstadoCalibracion.text = "Conecta el dispositivo en Telemetría para calibrar"
            tvEstadoCalibracion.setTextColor(ContextCompat.getColor(ctx, R.color.md_theme_onSurfaceVariant))
        }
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
            try {
                ivAvatar.setImageURI(Uri.parse(fotoUri))
                ivAvatar.visibility = View.VISIBLE
                tvIniciales.visibility = View.GONE
            } catch (_: Exception) {
                mostrarIniciales(nombre, email)
            }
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

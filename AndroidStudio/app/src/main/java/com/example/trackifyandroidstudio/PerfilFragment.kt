package com.example.trackifyandroidstudio

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class PerfilFragment : Fragment(R.layout.fragment_perfil) {

    private lateinit var sessionManager: SessionManager
    private lateinit var tvIniciales: TextView
    private lateinit var ivAvatar: ImageView
    private lateinit var tvNombre: TextView
    private lateinit var tvEmail: TextView
    private lateinit var tvPais: TextView
    private lateinit var tvBio: TextView
    private lateinit var tvDetalleNombre: TextView
    private lateinit var tvDetallePais: TextView
    private lateinit var tvDetalleEmail: TextView
    private lateinit var tvEstadoCalibracion: TextView
    private lateinit var btnIniciarCalibracion: MaterialButton

    private val cambiarFotoLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null && isAdded) {
            try {
                requireContext().contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            val uriStr = uri.toString()
            sessionManager.actualizarPerfilLocal(
                nombre = sessionManager.obtenerNombre(),
                pais = sessionManager.obtenerPais(),
                biografia = sessionManager.obtenerBiografia(),
                fotoUri = uriStr
            )
            sincronizarConServidor(
                sessionManager.obtenerNombre(),
                sessionManager.obtenerPais(),
                sessionManager.obtenerBiografia(),
                uriStr
            )
            refrescarDatosEnPantalla()
            Toast.makeText(requireContext(), "Foto de perfil actualizada", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sessionManager = SessionManager(requireContext())

        tvIniciales = view.findViewById(R.id.tvInicialesPiloto)
        ivAvatar = view.findViewById(R.id.ivAvatarPerfil)
        tvNombre = view.findViewById(R.id.tvNombrePiloto)
        tvEmail = view.findViewById(R.id.tvEmailPiloto)
        tvPais = view.findViewById(R.id.tvPaisPiloto)
        tvBio = view.findViewById(R.id.tvBioPiloto)
        tvDetalleNombre = view.findViewById(R.id.tvDetalleNombre)
        tvDetallePais = view.findViewById(R.id.tvDetallePais)
        tvDetalleEmail = view.findViewById(R.id.tvDetalleEmail)
        tvEstadoCalibracion = view.findViewById(R.id.tvEstadoCalibracionPerfil)
        btnIniciarCalibracion = view.findViewById(R.id.btnIniciarCalibracion)

        refrescarDatosEnPantalla()
        actualizarEstadoCalibracion()

        btnIniciarCalibracion.setOnClickListener {
            startActivity(Intent(requireContext(), CalibracionActivity::class.java))
        }

        view.findViewById<MaterialCardView>(R.id.cardAvatarPerfil).setOnClickListener {
            cambiarFotoLauncher.launch(arrayOf("image/*"))
        }

        view.findViewById<MaterialButton>(R.id.btnEditarPerfil).setOnClickListener {
            mostrarDialogoEditarPerfil()
        }

        view.findViewById<MaterialButton>(R.id.btnCerrarSesion).setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Cerrar sesión")
                .setMessage("¿Seguro que quieres salir de tu cuenta?")
                .setPositiveButton("Sí, salir") { _, _ ->
                    sessionManager.cerrarSesion()
                    val intent = Intent(requireContext(), LoginActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    }
                    startActivity(intent)
                    requireActivity().finish()
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && isAdded) {
            refrescarDatosEnPantalla()
            actualizarEstadoCalibracion()
        }
    }

    private fun obtenerTelemetriaFragment(): TelemetriaFragment? {
        return activity?.supportFragmentManager?.findFragmentByTag("TELEMETRIA") as? TelemetriaFragment
    }

    private fun actualizarEstadoCalibracion() {
        val ctx = context ?: return
        val conectado = obtenerTelemetriaFragment()?.estaConectadoESP32() == true
        btnIniciarCalibracion.isEnabled = conectado
        if (conectado) {
            tvEstadoCalibracion.text = "Dispositivo conectado · Listo para calibrar"
            tvEstadoCalibracion.setTextColor(ContextCompat.getColor(ctx, R.color.md_theme_secondary))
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
        tvDetalleEmail.text = email

        tvDetalleNombre.text = nombre.ifBlank { "Sin especificar" }
        tvDetalleNombre.setTextColor(
            ContextCompat.getColor(ctx, if (nombre.isBlank()) R.color.md_theme_onSurfaceVariant else R.color.md_theme_onSurface)
        )

        tvPais.text = pais.ifBlank { "País sin especificar" }
        tvDetallePais.text = pais.ifBlank { "Sin especificar" }
        tvDetallePais.setTextColor(
            ContextCompat.getColor(ctx, if (pais.isBlank()) R.color.md_theme_onSurfaceVariant else R.color.md_theme_onSurface)
        )

        if (bio.isBlank()) {
            tvBio.text = "Aún no has añadido una descripción. Pulsa en Editar perfil para presentarte."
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

    private fun mostrarDialogoEditarPerfil() {
        val ctx = requireContext()
        val dp = resources.displayMetrics.density

        val scroll = ScrollView(ctx)
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((24 * dp).toInt(), (12 * dp).toInt(), (24 * dp).toInt(), (4 * dp).toInt())
        }
        scroll.addView(container)

        val tilNombre = TextInputLayout(ctx).apply {
            hint = "Nombre o alias de piloto"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            setBoxCornerRadii(12 * dp, 12 * dp, 12 * dp, 12 * dp)
        }
        val etNombre = TextInputEditText(tilNombre.context).apply {
            setText(sessionManager.obtenerNombre())
        }
        tilNombre.addView(etNombre)

        val tilPais = TextInputLayout(
            ctx,
            null,
            com.google.android.material.R.attr.textInputOutlinedExposedDropdownMenuStyle
        ).apply {
            hint = "País"
            setBoxCornerRadii(12 * dp, 12 * dp, 12 * dp, 12 * dp)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (12 * dp).toInt() }
        }
        val paises = listOf(
            "España", "México", "Argentina", "Colombia", "Chile",
            "Perú", "Portugal", "Francia", "Italia", "Alemania",
            "Reino Unido", "Estados Unidos", "Otro"
        )
        val actvPais = MaterialAutoCompleteTextView(tilPais.context).apply {
            inputType = android.text.InputType.TYPE_NULL
            setAdapter(ArrayAdapter(ctx, android.R.layout.simple_list_item_1, paises))
            setText(sessionManager.obtenerPais(), false)
        }
        tilPais.addView(actvPais)

        val tilBio = TextInputLayout(ctx).apply {
            hint = "Descripción / Bio"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            setBoxCornerRadii(12 * dp, 12 * dp, 12 * dp, 12 * dp)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (12 * dp).toInt() }
        }
        val etBio = TextInputEditText(tilBio.context).apply {
            minLines = 3
            setText(sessionManager.obtenerBiografia())
        }
        tilBio.addView(etBio)

        val btnFoto = MaterialButton(
            ctx,
            null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle
        ).apply {
            text = "Cambiar foto de perfil"
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (14 * dp).toInt() }
            setOnClickListener {
                cambiarFotoLauncher.launch(arrayOf("image/*"))
            }
        }

        container.addView(tilNombre)
        container.addView(tilPais)
        container.addView(tilBio)
        container.addView(btnFoto)

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Editar perfil")
            .setView(scroll)
            .setPositiveButton("Guardar cambios") { _, _ ->
                val nuevoNombre = etNombre.text?.toString()?.trim().orEmpty()
                val nuevoPais = actvPais.text?.toString()?.trim().orEmpty()
                val nuevaBio = etBio.text?.toString()?.trim().orEmpty()
                val fotoActual = sessionManager.obtenerFotoUri()

                sessionManager.actualizarPerfilLocal(nuevoNombre, nuevoPais, nuevaBio, fotoActual)
                sincronizarConServidor(nuevoNombre, nuevoPais, nuevaBio, fotoActual)
                refrescarDatosEnPantalla()
                Toast.makeText(ctx, "Perfil actualizado", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun sincronizarConServidor(nombre: String, pais: String, bio: String, foto: String) {
        val token = sessionManager.obtenerToken() ?: return
        val req = PerfilUpdateRequest(nombre, pais, bio, foto)
        RetrofitClient.api.actualizarPerfil("Bearer $token", req).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {}
            override fun onFailure(call: Call<Void>, t: Throwable) {}
        })
    }
}
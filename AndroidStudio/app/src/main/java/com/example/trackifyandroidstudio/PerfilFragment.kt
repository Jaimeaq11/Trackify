package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class PerfilFragment : Fragment(R.layout.fragment_perfil) {

    companion object {
        private const val PALABRA_CONFIRMACION = "ELIMINAR"
    }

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
        tvEstadoCalibracion = view.findViewById(R.id.tvEstadoCalibracionPerfil)
        rowCalibrar = view.findViewById(R.id.rowCalibrarSensor)
        layoutFilaCalibrar = view.findViewById(R.id.layoutFilaCalibrar)
        tvStatRutas = view.findViewById(R.id.tvStatRutas)
        tvStatDistancia = view.findViewById(R.id.tvStatDistancia)
        tvStatTiempo = view.findViewById(R.id.tvStatTiempo)
        tvStatInclinacion = view.findViewById(R.id.tvStatInclinacion)
        tvStatLados = view.findViewById(R.id.tvStatLados)
        tvStatVelocidad = view.findViewById(R.id.tvStatVelocidad)

        refrescarDatosEnPantalla()
        actualizarEstadoCalibracion()
        cargarEstadisticas()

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

        view.findViewById<MaterialCardView>(R.id.rowMisMotos).setOnClickListener {
            startActivity(Intent(requireContext(), MotosActivity::class.java))
        }
        rowCalibrar.setOnClickListener {
            startActivity(Intent(requireContext(), CalibracionActivity::class.java))
        }

        view.findViewById<MaterialCardView>(R.id.rowCerrarSesion).setOnClickListener {
            confirmarCerrarSesion()
        }

        view.findViewById<MaterialCardView>(R.id.rowEliminarCuenta).setOnClickListener {
            confirmarEliminarCuenta()
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && isAdded) {
            refrescarDatosEnPantalla()
            actualizarEstadoCalibracion()
            cargarEstadisticas() // por si se ha guardado o borrado alguna ruta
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

    /**
     * Diálogo de "Eliminar cuenta": hay que escribir ELIMINAR para activar el botón
     * (vale también para quien entra con Google, que no tiene contraseña).
     */
    private fun confirmarEliminarCuenta() {
        val ctx = requireContext()
        val dp = resources.displayMetrics.density

        val etConfirmacion = TextInputEditText(ctx).apply {
            isSingleLine = true
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
        }
        val tilConfirmacion = TextInputLayout(
            ctx, null, com.google.android.material.R.attr.textInputOutlinedStyle
        ).apply {
            hint = "Escribe $PALABRA_CONFIRMACION"
            addView(etConfirmacion)
        }
        val progreso = LinearProgressIndicator(ctx).apply {
            isIndeterminate = true
            visibility = View.GONE
        }
        val contenedor = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((24 * dp).toInt(), (8 * dp).toInt(), (24 * dp).toInt(), 0)
            addView(tilConfirmacion)
            addView(progreso, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (16 * dp).toInt() })
        }

        val dialog = MaterialAlertDialogBuilder(ctx)
            .setTitle("¿Eliminar tu cuenta?")
            .setMessage(
                "Se borrarán para siempre tu perfil, todas tus rutas y su telemetría. " +
                    "Esta acción no se puede deshacer."
            )
            .setView(contenedor)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Eliminar cuenta", null) // el click se gestiona abajo para no cerrar el diálogo
            .create()

        dialog.setOnShowListener {
            val btnEliminar = dialog.getButton(DialogInterface.BUTTON_POSITIVE)
            val btnCancelar = dialog.getButton(DialogInterface.BUTTON_NEGATIVE)
            btnEliminar.setTextColor(ContextCompat.getColor(ctx, R.color.md_theme_error))
            btnEliminar.isEnabled = false

            etConfirmacion.doAfterTextChanged {
                btnEliminar.isEnabled = it?.toString()?.trim() == PALABRA_CONFIRMACION
            }

            btnEliminar.setOnClickListener {
                // Estado de carga: bloquea todo para evitar dobles envíos
                btnEliminar.isEnabled = false
                btnCancelar.isEnabled = false
                tilConfirmacion.isEnabled = false
                dialog.setCancelable(false)
                progreso.visibility = View.VISIBLE
                eliminarCuenta(dialog)
            }
        }
        dialog.show()
    }

    private fun eliminarCuenta(dialog: androidx.appcompat.app.AlertDialog) {
        val token = sessionManager.obtenerToken()
        if (token.isNullOrEmpty()) {
            dialog.dismiss()
            Snackbar.make(rootView, "Tu sesión ha caducado. Vuelve a iniciar sesión.", Snackbar.LENGTH_LONG).show()
            return
        }

        RetrofitClient.api.eliminarCuenta("Bearer $token").enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                dialog.dismiss()
                if (!isAdded) return
                if (response.isSuccessful) {
                    salirTrasEliminar()
                } else {
                    Snackbar.make(
                        rootView, "No se pudo eliminar la cuenta (${response.code()})", Snackbar.LENGTH_LONG
                    ).show()
                }
            }

            override fun onFailure(call: Call<Void>, t: Throwable) {
                dialog.dismiss()
                if (!isAdded) return
                Snackbar.make(
                    rootView, "No se pudo conectar con el servidor. Revisa tu conexión.", Snackbar.LENGTH_LONG
                ).show()
            }
        })
    }

    /** Limpia todo lo local (sesión y fotos guardadas) y vuelve al login. */
    private fun salirTrasEliminar() {
        val ctx = requireContext()
        ctx.filesDir.listFiles { f -> f.name.startsWith("avatar_") }?.forEach { it.delete() }
        sessionManager.cerrarSesion()

        Toast.makeText(ctx, "Cuenta eliminada", Toast.LENGTH_LONG).show()
        startActivity(Intent(ctx, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        requireActivity().finish()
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

    /** Sin dispositivo la fila se muestra deshabilitada, explicando el motivo. */
    private fun actualizarEstadoCalibracion() {
        val ctx = context ?: return
        val conectado = ConexionBle.estaConectado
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

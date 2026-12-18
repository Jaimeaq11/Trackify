package com.example.trackifyandroidstudio

import android.content.ActivityNotFoundException
import android.content.DialogInterface
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/** Ajustes: apariencia, grabación, dispositivo, cuenta e información de la app. Se llega con el ⚙️ de Perfil. */
class AjustesActivity : AppCompatActivity() {

    companion object {
        private const val PALABRA_CONFIRMACION = "ELIMINAR"
    }

    private lateinit var sessionManager: SessionManager
    private lateinit var rootView: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ajustes)

        sessionManager = SessionManager(this)
        rootView = findViewById(R.id.rootAjustes)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.appBarAjustes)) { view, insets ->
            view.updatePadding(top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.scrollAjustes)) { view, insets ->
            view.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom)
            insets
        }
        findViewById<MaterialToolbar>(R.id.topAppBarAjustes).setNavigationOnClickListener { finish() }

        prepararInterruptor(R.id.rowModoOscuro, R.id.switchModoOscuro, Ajustes.modoOscuro(this)) {
            Ajustes.guardarModoOscuro(this, it)
        }
        prepararInterruptor(R.id.rowPantallaEncendida, R.id.switchPantallaEncendida, Ajustes.pantallaEncendida(this)) {
            Ajustes.guardarPantallaEncendida(this, it)
        }

        alPulsar(R.id.rowPermisos) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        }
        alPulsar(R.id.rowCalibrarSensor) { startActivity(Intent(this, CalibracionActivity::class.java)) }
        alPulsar(R.id.rowCambiarContrasenia) { abrirWeb("recuperar") }
        alPulsar(R.id.rowCerrarSesion) { confirmarCerrarSesion() }
        alPulsar(R.id.rowPrivacidad) { abrirWeb("privacidad") }
        alPulsar(R.id.rowEliminarCuenta) { confirmarEliminarCuenta() }
        findViewById<TextView>(R.id.tvVersion).text = BuildConfig.VERSION_NAME
    }

    override fun onResume() {
        super.onResume()
        actualizarEstadoCalibracion()
    }

    private fun alPulsar(fila: Int, accion: () -> Unit) {
        findViewById<MaterialCardView>(fila).setOnClickListener { accion() }
    }

    /** Fila con interruptor: se cambia tocando cualquier parte de ella. */
    private fun prepararInterruptor(fila: Int, interruptor: Int, valor: Boolean, alCambiar: (Boolean) -> Unit) {
        val vista = findViewById<MaterialSwitch>(interruptor)
        vista.isSaveEnabled = false // manda lo guardado en Ajustes, no el estado de la vista
        vista.isChecked = valor
        alPulsar(fila) {
            vista.toggle()
            alCambiar(vista.isChecked)
        }
    }

    /** Páginas de la web de Trackify (recuperar contraseña, privacidad) en el navegador. */
    private fun abrirWeb(ruta: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RetrofitClient.BASE_URL + ruta)))
        } catch (_: ActivityNotFoundException) {
            Snackbar.make(rootView, "No hay ningún navegador para abrir la página", Snackbar.LENGTH_LONG).show()
        }
    }

    /** Sin dispositivo la fila se muestra deshabilitada, explicando el motivo. */
    private fun actualizarEstadoCalibracion() {
        val conectado = ConexionBle.estaConectado
        findViewById<View>(R.id.rowCalibrarSensor).isEnabled = conectado
        findViewById<View>(R.id.layoutFilaCalibrar).alpha = if (conectado) 1f else 0.6f
        findViewById<TextView>(R.id.tvEstadoCalibracion).text =
            if (conectado) "Ajusta el punto cero al instalar el dispositivo en la moto"
            else "Conecta el dispositivo en Telemetría para calibrar"
    }

    private fun confirmarCerrarSesion() {
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("¿Cerrar sesión?")
            .setMessage("Tendrás que volver a iniciar sesión para registrar y ver tus rutas.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Cerrar sesión") { _, _ ->
                sessionManager.cerrarSesion()
                val intent = Intent(this, LoginActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                finish()
            }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE)
                .setTextColor(ContextCompat.getColor(this, R.color.md_theme_error))
        }
        dialog.show()
    }

    /**
     * Diálogo de "Eliminar cuenta": hay que escribir ELIMINAR para activar el botón
     * (vale también para quien entra con Google, que no tiene contraseña).
     */
    private fun confirmarEliminarCuenta() {
        val ctx = this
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
                if (isFinishing || isDestroyed) return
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
                if (isFinishing || isDestroyed) return
                Snackbar.make(
                    rootView, "No se pudo conectar con el servidor. Revisa tu conexión.", Snackbar.LENGTH_LONG
                ).show()
            }
        })
    }

    /** Limpia todo lo local (sesión y fotos guardadas) y vuelve al login. */
    private fun salirTrasEliminar() {
        val ctx = this
        ctx.filesDir.listFiles { f -> f.name.startsWith("avatar_") }?.forEach { it.delete() }
        sessionManager.cerrarSesion()

        Toast.makeText(ctx, "Cuenta eliminada", Toast.LENGTH_LONG).show()
        startActivity(Intent(ctx, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }
}

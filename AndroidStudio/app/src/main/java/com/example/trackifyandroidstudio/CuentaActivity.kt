package com.example.trackifyandroidstudio

import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/** Cuenta (Ajustes › Cuenta): correo, contraseña, cerrar sesión y eliminar la cuenta. */
class CuentaActivity : AppCompatActivity() {

    companion object {
        private const val PALABRA_CONFIRMACION = "ELIMINAR"
    }

    private lateinit var sessionManager: SessionManager
    private lateinit var rootView: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cuenta)
        sessionManager = SessionManager(this)
        rootView = findViewById(R.id.rootCuenta)
        prepararPantalla(findViewById(R.id.contenidoPantalla))

        findViewById<TextView>(R.id.tvCorreoCuenta).text = sessionManager.obtenerEmail()
        findViewById<View>(R.id.rowCambiarContrasenia).setOnClickListener { abrirWeb("recuperar") }
        findViewById<View>(R.id.rowCerrarSesion).setOnClickListener { confirmarCerrarSesion() }
        findViewById<View>(R.id.rowEliminarCuenta).setOnClickListener { confirmarEliminarCuenta() }
    }

    private fun confirmarCerrarSesion() {
        if (GrabacionRuta.hayRuta) {
            avisarRutaSinTerminar(this, "Guárdala o descártala antes de cerrar sesión.")
            return
        }
        val porRetirar = RutasPendientes.almacen(this).de(sessionManager.obtenerEmail()).any { it.retirar }
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Cerrar sesión?")
            .setMessage(
                "Tendrás que volver a iniciar sesión para registrar y ver tus rutas." +
                    (if (RutasPendientes.lista(this).all { it.noPublicada }) "" else
                        "\n\nTienes rutas sin subir: se quedan en este móvil y se subirán cuando vuelvas a entrar con esta cuenta.") +
                    if (porRetirar) "\n\nUna ruta que no querías publicar puede seguir viéndose hasta que vuelvas a entrar." else ""
            )
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Cerrar sesión") { _, _ ->
                sessionManager.cerrarSesion()
                val intent = Intent(this, LoginActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                finish()
            }
            .show()
            .marcarDestructivo()
    }

    /**
     * Diálogo de "Eliminar cuenta": hay que escribir ELIMINAR para activar el botón
     * (vale también para quien entra con Google, que no tiene contraseña).
     */
    private fun confirmarEliminarCuenta() {
        if (GrabacionRuta.hayRuta) {
            avisarRutaSinTerminar(this, "Guárdala o descártala antes de eliminar la cuenta.")
            return
        }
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
                "Se borrarán para siempre tu perfil y todas tus rutas. " +
                    "Esta acción no se puede deshacer."
            )
            .setView(contenedor)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Eliminar cuenta", null) // el click se gestiona abajo para no cerrar el diálogo
            .create()

        dialog.setOnShowListener {
            val btnEliminar = dialog.getButton(DialogInterface.BUTTON_POSITIVE)
            val btnCancelar = dialog.getButton(DialogInterface.BUTTON_NEGATIVE)
            dialog.marcarDestructivo()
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
                        rootView, "No se pudo eliminar la cuenta. Inténtalo más tarde.", Snackbar.LENGTH_LONG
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
        RutasPendientes.borrarDe(ctx, sessionManager.obtenerEmail())
        AvisoMoto.quitar(ctx)
        sessionManager.cerrarSesion()

        Toast.makeText(ctx, "Cuenta eliminada", Toast.LENGTH_LONG).show()
        startActivity(Intent(ctx, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }
}

package com.example.trackifyandroidstudio

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class RegistroActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_registro)
        Animaciones.entradaContenido(this)

        findViewById<MaterialToolbar>(R.id.topAppBarRegistro).setNavigationOnClickListener {
            finish()
        }

        val tilEmail = findViewById<TextInputLayout>(R.id.tilRegEmail)
        val tilPassword = findViewById<TextInputLayout>(R.id.tilRegPassword)
        val tilConfirmar = findViewById<TextInputLayout>(R.id.tilRegConfirmar)

        val etEmail = findViewById<TextInputEditText>(R.id.etRegEmail)
        val etPassword = findViewById<TextInputEditText>(R.id.etRegPassword)
        val etConfirmar = findViewById<TextInputEditText>(R.id.etRegConfirmar)

        val btnRegistrar = findViewById<MaterialButton>(R.id.btnRegistrar)
        val tvIrALogin = findViewById<MaterialButton>(R.id.tvIrALogin)

        tvIrALogin.setOnClickListener { finish() }

        val btnGoogle = findViewById<MaterialButton>(R.id.btnRegGoogle)
        btnGoogle.setOnClickListener {
            GoogleAuthHelper.iniciarSesion(this, btnGoogle) { mensaje -> mostrarError(mensaje) }
        }

        etConfirmar.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                btnRegistrar.performClick()
                true
            } else {
                false
            }
        }

        btnRegistrar.setOnClickListener {
            tilEmail.error = null
            tilPassword.error = null
            tilConfirmar.error = null

            val email = etEmail.text?.toString()?.trim().orEmpty()
            val pass = etPassword.text?.toString()?.trim().orEmpty()
            val confirmar = etConfirmar.text?.toString()?.trim().orEmpty()

            var valido = true
            if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                tilEmail.error = "Introduce un correo válido"
                valido = false
            }
            if (pass.length < 6) {
                tilPassword.error = "Mínimo 6 caracteres"
                valido = false
            }
            if (pass != confirmar) {
                tilConfirmar.error = "Las contraseñas no coinciden"
                valido = false
            }
            if (!valido) return@setOnClickListener

            btnRegistrar.isEnabled = false
            btnRegistrar.text = "Creando cuenta…"

            val request = RegistroRequest(nombre = "", email = email, contrasenia = pass)
            RetrofitClient.api.registrarMovil(request).enqueue(object : Callback<RegistroResponse> {
                override fun onResponse(call: Call<RegistroResponse>, response: Response<RegistroResponse>) {
                    btnRegistrar.isEnabled = true
                    btnRegistrar.text = "Crear cuenta"

                    if (response.isSuccessful) {
                        // La cuenta no entra hasta pulsar el enlace del correo
                        mostrarRevisaTuCorreo(email)
                    } else {
                        val rawError = response.errorBody()?.string()?.trim().orEmpty()
                        val esTextoLegible = rawError.isNotBlank() && !rawError.startsWith("<") && !rawError.startsWith("{")
                        if (response.code() == 409 || rawError.contains("existe", ignoreCase = true) ||
                            rawError.contains("registrado", ignoreCase = true)
                        ) {
                            // El problema es el correo: se marca en su campo
                            tilEmail.error = if (esTextoLegible) rawError else "Ya existe una cuenta con este correo"
                        } else {
                            mostrarError(if (esTextoLegible) rawError else "No se pudo crear la cuenta. Inténtalo de nuevo.")
                        }
                    }
                }

                override fun onFailure(call: Call<RegistroResponse>, t: Throwable) {
                    btnRegistrar.isEnabled = true
                    btnRegistrar.text = "Crear cuenta"
                    mostrarError("No se pudo conectar con el servidor. Revisa tu conexión.")
                }
            })
        }
    }

    private fun mostrarRevisaTuCorreo(email: String) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Revisa tu correo")
            .setMessage("Te hemos enviado un enlace a $email. Púlsalo y entrarás directamente en la app.\n\n" +
                    "El enlace caduca en 24 horas. Si no lo ves, mira en spam.")
            .setCancelable(false)
            .setPositiveButton("Abrir correo") { _, _ -> abrirAppCorreo() }
            .setNegativeButton("Ahora no") { _, _ -> finish() }
            .show()
    }

    /** Abre la app de correo del móvil (Gmail, Outlook…) y vuelve al login por debajo. */
    private fun abrirAppCorreo() {
        val intent = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_EMAIL)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            // Toast y no Snackbar: la pantalla se cierra justo después
            Toast.makeText(this, "No hay ninguna app de correo en el móvil", Toast.LENGTH_LONG).show()
        }
        finish()
    }

    private fun mostrarError(mensaje: String) {
        Snackbar.make(findViewById(android.R.id.content), mensaje, Snackbar.LENGTH_LONG).show()
    }
}

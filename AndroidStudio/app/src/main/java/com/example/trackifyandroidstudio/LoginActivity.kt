package com.example.trackifyandroidstudio

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class LoginActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        super.onCreate(savedInstanceState)

        sessionManager = SessionManager(this)

        if (sessionManager.obtenerToken() != null) {
            irAMainActivity()
            return
        }

        setContentView(R.layout.activity_login)
        Animaciones.entradaContenido(this)

        findViewById<MaterialButton>(R.id.tvIrARegistro).setOnClickListener {
            startActivity(Intent(this, RegistroActivity::class.java))
        }

        val btnGoogle = findViewById<MaterialButton>(R.id.btnGoogle)
        btnGoogle.setOnClickListener {
            GoogleAuthHelper.iniciarSesion(this, btnGoogle) { mensaje ->
                Snackbar.make(findViewById(android.R.id.content), mensaje, Snackbar.LENGTH_LONG).show()
            }
        }

        val tilEmail = findViewById<TextInputLayout>(R.id.tilEmail)
        val tilPassword = findViewById<TextInputLayout>(R.id.tilPassword)
        val etEmail = findViewById<TextInputEditText>(R.id.etEmail)
        val etPassword = findViewById<TextInputEditText>(R.id.etPassword)
        val btnEntrar = findViewById<MaterialButton>(R.id.btnEntrar)

        // Recuperar la contraseña se hace en la web (llega un enlace por correo)
        findViewById<MaterialButton>(R.id.btnOlvidoContrasenia).setOnClickListener {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(RetrofitClient.BASE_URL + "recuperar")))
            } catch (_: android.content.ActivityNotFoundException) {
                Snackbar.make(it, "No hay ningún navegador para abrir la recuperación", Snackbar.LENGTH_LONG).show()
            }
        }

        etEmail.doAfterTextChanged {
            tilEmail.error = null
            tilPassword.error = null
        }
        etPassword.doAfterTextChanged {
            tilPassword.error = null
        }

        etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                btnEntrar.performClick()
                true
            } else {
                false
            }
        }

        btnEntrar.setOnClickListener {
            tilEmail.error = null
            tilPassword.error = null

            val email = etEmail.text?.toString()?.trim().orEmpty()
            val password = etPassword.text?.toString()?.trim().orEmpty()

            var valido = true
            if (email.isEmpty()) {
                tilEmail.error = "Introduce tu correo electrónico"
                valido = false
            }
            if (password.isEmpty()) {
                tilPassword.error = "Introduce tu contraseña"
                valido = false
            }
            if (!valido) return@setOnClickListener

            btnEntrar.isEnabled = false
            btnEntrar.text = "Iniciando sesión…"

            RetrofitClient.api.login(LoginRequest(email, password)).enqueue(object : Callback<AuthResponse> {
                override fun onResponse(call: Call<AuthResponse>, response: Response<AuthResponse>) {
                    btnEntrar.isEnabled = true
                    btnEntrar.text = "Iniciar sesión"

                    if (response.isSuccessful && response.body() != null) {
                        val datos = response.body()!!
                        val completado = datos.onboardingCompletado ?: !datos.nombre.isNullOrBlank()
                        sessionManager.guardarSesion(
                            token = datos.token,
                            nombre = datos.nombre.orEmpty(),
                            email = datos.email,
                            pais = datos.pais.orEmpty(),
                            biografia = datos.biografia.orEmpty(),
                            fotoUri = datos.fotoURL.orEmpty(),
                            onboardingCompletado = completado
                        )
                        if (completado) {
                            irAMainActivity()
                        } else {
                            startActivity(Intent(this@LoginActivity, OnboardingActivity::class.java))
                            finish()
                        }
                    } else {
                        val rawError = response.errorBody()?.string()?.trim().orEmpty()
                        val errorMsg = when {
                            rawError.isNotBlank() && !rawError.startsWith("<") && !rawError.startsWith("{") -> rawError
                            response.code() == 401 || response.code() == 403 -> "Correo o contraseña incorrectos"
                            else -> "Error al iniciar sesión (${response.code()})"
                        }
                        // Error inline en el campo, sin Toast
                        tilPassword.error = errorMsg
                        if (VerificacionCorreo.esCuentaSinVerificar(response.code(), rawError)) {
                            val raiz = findViewById<View>(android.R.id.content)
                            Snackbar.make(raiz, "¿No te llegó el enlace?", Snackbar.LENGTH_LONG)
                                .setDuration(8000)
                                .setAction("Reenviar") { VerificacionCorreo.reenviar(raiz, email) }
                                .show()
                        }
                    }
                }

                override fun onFailure(call: Call<AuthResponse>, t: Throwable) {
                    btnEntrar.isEnabled = true
                    btnEntrar.text = "Iniciar sesión"
                    Snackbar.make(
                        findViewById(android.R.id.content),
                        "No se pudo conectar con el servidor. Revisa tu conexión.",
                        Snackbar.LENGTH_LONG
                    ).setAction("Reintentar") { btnEntrar.performClick() }.show()
                }
            })
        }
    }

    private fun irAMainActivity() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
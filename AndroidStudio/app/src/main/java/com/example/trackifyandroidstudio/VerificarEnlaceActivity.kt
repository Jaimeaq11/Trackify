package com.example.trackifyandroidstudio

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.CircularProgressIndicator
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/**
 * Se abre cuando se pulsa el enlace del correo de verificación en el móvil
 * (https://trackify-sc4j.onrender.com/verificar?token=...). Android lo manda aquí
 * en vez de al navegador gracias a los App Links (ver AndroidManifest y /.well-known/assetlinks.json).
 * Manda el token al servidor, que verifica la cuenta y devuelve la sesión: se entra sin contraseña.
 */
class VerificarEnlaceActivity : AppCompatActivity() {

    private lateinit var progreso: CircularProgressIndicator
    private lateinit var titulo: TextView
    private lateinit var mensaje: TextView
    private lateinit var btnLogin: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_verificar_enlace)

        progreso = findViewById(R.id.progresoVerificar)
        titulo = findViewById(R.id.tvTituloVerificar)
        mensaje = findViewById(R.id.tvMensajeVerificar)
        btnLogin = findViewById(R.id.btnIrALogin)
        btnLogin.setOnClickListener { irA(LoginActivity::class.java) }

        val token = intent?.data?.getQueryParameter("token")
        if (token.isNullOrBlank()) {
            mostrarError("Este enlace no es válido. Pide otro desde el inicio de sesión.")
            return
        }
        verificar(token)
    }

    private fun verificar(token: String) {
        RetrofitClient.api.verificarCorreo(VerificarCorreoRequest(token)).enqueue(object : Callback<AuthResponse> {
            override fun onResponse(call: Call<AuthResponse>, response: Response<AuthResponse>) {
                val datos = response.body()
                if (response.isSuccessful && datos != null) {
                    entrar(datos)
                } else {
                    val texto = response.errorBody()?.string()?.trim().orEmpty()
                    mostrarError(
                        if (texto.isNotBlank() && !texto.startsWith("<") && !texto.startsWith("{")) texto
                        else "Este enlace ya no vale. Pide otro desde el inicio de sesión."
                    )
                }
            }

            override fun onFailure(call: Call<AuthResponse>, t: Throwable) {
                mostrarError("No se pudo conectar con el servidor. Revisa tu conexión y vuelve a pulsar el enlace.")
            }
        })
    }

    /** Guarda la sesión igual que el login y lleva a la bienvenida (o al inicio si ya la hizo). */
    private fun entrar(datos: AuthResponse) {
        val completado = datos.onboardingCompletado ?: false
        SessionManager(this).guardarSesion(
            token = datos.token,
            nombre = datos.nombre.orEmpty(),
            email = datos.email,
            pais = datos.pais.orEmpty(),
            biografia = datos.biografia.orEmpty(),
            fotoUri = datos.fotoURL.orEmpty(),
            onboardingCompletado = completado
        )
        irA(if (completado) MainActivity::class.java else OnboardingActivity::class.java)
    }

    private fun mostrarError(texto: String) {
        progreso.visibility = View.GONE
        titulo.text = "No se pudo verificar"
        mensaje.text = texto
        btnLogin.visibility = View.VISIBLE
    }

    private fun irA(destino: Class<*>) {
        startActivity(Intent(this, destino).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }
}

package com.example.trackifyandroidstudio

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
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
    private var verificando = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_verificar_enlace)

        progreso = findViewById(R.id.progresoVerificar)
        titulo = findViewById(R.id.tvTituloVerificar)
        mensaje = findViewById(R.id.tvMensajeVerificar)
        btnLogin = findViewById(R.id.btnIrALogin)
        abrirEnlace()
    }

    /** Se ha vuelto a pulsar el enlace con esta pantalla aún abierta, por ejemplo con un aviso. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (verificando) return
        setIntent(intent)
        abrirEnlace()
    }

    private fun abrirEnlace() {
        // Antes de gastar el enlace, que solo vale una vez: así se puede pulsar cuando la ruta esté guardada
        if (rutaDeOtraSesion()) {
            mostrarRutaSinTerminar("Guárdala o descártala antes de abrir este enlace. Después, vuelve a pulsarlo.")
            return
        }
        val token = intent?.data?.getQueryParameter("token")
        if (token.isNullOrBlank()) {
            mostrarError("Este enlace no es válido. Pide otro desde el inicio de sesión.")
            return
        }
        verificar(token)
    }

    /** La ruta a medias es de la cuenta que la empezó: si se cambia de cuenta, se guardaría en la nueva. */
    private fun rutaDeOtraSesion() = GrabacionRuta.hayRuta && SessionManager(this).obtenerToken() != null

    private fun verificar(token: String) {
        verificando = true
        progreso.visibility = View.VISIBLE
        titulo.text = "Verificando tu cuenta…"
        mensaje.text = "Un momento, enseguida entras."
        btnLogin.visibility = View.GONE
        RetrofitClient.api.verificarCorreo(VerificarCorreoRequest(token)).enqueue(object : Callback<AuthResponse> {
            override fun onResponse(call: Call<AuthResponse>, response: Response<AuthResponse>) {
                verificando = false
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
                verificando = false
                mostrarError("No se pudo conectar con el servidor. Revisa tu conexión y vuelve a pulsar el enlace.")
            }
        })
    }

    /** Guarda la sesión igual que el login y lleva a la bienvenida (o al inicio si ya la hizo). */
    private fun entrar(datos: AuthResponse) {
        // El servidor puede tardar un minuto en contestar: da tiempo a salir de aquí y empezar una ruta
        if (rutaDeOtraSesion()) {
            mostrarRutaSinTerminar("Tu cuenta ya está verificada. Guarda o descarta la ruta antes de entrar en ella.")
            return
        }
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

    private fun mostrarError(texto: String) =
        mostrarAviso("No se pudo verificar", texto, "Ir a iniciar sesión") { irA(LoginActivity::class.java) }

    /** Vuelve a la pantalla que hubiera debajo sin rehacerla: puede ser la de guardar la ruta, con cosas escritas. */
    private fun mostrarRutaSinTerminar(texto: String) =
        mostrarAviso("Tienes una ruta sin terminar", texto, "Volver a la app") {
            if (isTaskRoot) irA(MainActivity::class.java) else finish()
        }

    private fun mostrarAviso(tituloAviso: String, texto: String, boton: String, alPulsar: () -> Unit) {
        progreso.visibility = View.GONE
        titulo.text = tituloAviso
        mensaje.text = texto
        btnLogin.text = boton
        btnLogin.setOnClickListener { alPulsar() }
        btnLogin.visibility = View.VISIBLE
    }

    private fun irA(destino: Class<*>) {
        startActivity(Intent(this, destino).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }
}

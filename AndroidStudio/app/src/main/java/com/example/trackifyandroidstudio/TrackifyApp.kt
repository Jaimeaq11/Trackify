package com.example.trackifyandroidstudio

import android.app.Application
import android.app.LocaleManager
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.LocaleList
import android.os.Looper
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/** Application de la app: aplica el tema al arrancar y reacciona a una sesión caducada desde cualquier pantalla. */
class TrackifyApp : Application() {

    override fun onCreate() {
        super.onCreate()
        instancia = this
        ponerEnEspaniol()
        Ajustes.aplicarTema(this)
        // Carga una ruta que se estuviera grabando si el proceso murió (se reanuda al abrir la app
        // o cuando el sistema vuelve a levantar GrabacionService)
        GrabacionRuta.inicializar(this)
        despertarServidor()
    }

    /** La app está en español: así también lo están el calendario y demás piezas de Android si el móvil va en otro idioma. */
    private fun ponerEnEspaniol() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val idiomas = getSystemService(LocaleManager::class.java)
            val espaniol = LocaleList.forLanguageTags("es-ES")
            if (idiomas.applicationLocales != espaniol) idiomas.applicationLocales = espaniol
        } else {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("es-ES"))
        }
    }

    /**
     * Render (plan gratis) duerme el servidor: se le da un toque nada más abrir la app
     * para que vaya arrancando mientras el usuario entra o carga el historial.
     * Da igual la respuesta, solo importa que llegue la petición.
     */
    private fun despertarServidor() {
        RetrofitClient.api.ping().enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {}
            override fun onFailure(call: Call<Void>, t: Throwable) {}
        })
    }

    companion object {
        private var instancia: TrackifyApp? = null
        private var avisando = false

        fun token(): String? = instancia?.let { SessionManager(it).obtenerToken() }

        /** Borra la sesión local y manda al login (se llama desde el interceptor de Retrofit). */
        fun sesionCaducada() {
            val app = instancia ?: return
            Handler(Looper.getMainLooper()).post {
                // Si fallan varias peticiones a la vez, solo se reacciona una vez
                if (avisando || SessionManager(app).obtenerToken() == null) return@post
                avisando = true
                SessionManager(app).cerrarSesion()
                Toast.makeText(app, "Tu sesión ha caducado. Vuelve a iniciar sesión.", Toast.LENGTH_LONG).show()
                app.startActivity(Intent(app, LoginActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                })
                avisando = false
            }
        }
    }
}

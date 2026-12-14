package com.example.trackifyandroidstudio

import android.view.View
import com.google.android.material.snackbar.Snackbar
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/**
 * Verificación del correo tras registrarse: la cuenta no entra hasta pulsar el enlace
 * que llega por correo. Aquí solo está el "reenviar enlace", que usan el registro y el login.
 */
object VerificacionCorreo {

    /** El servidor manda un 403 cuyo texto empieza por "Verifica" si la cuenta no está verificada. */
    fun esCuentaSinVerificar(codigo: Int, mensaje: String): Boolean =
        codigo == 403 && mensaje.startsWith("Verifica")

    fun reenviar(vista: View, email: String) {
        RetrofitClient.api.reenviarVerificacion(ReenviarVerificacionRequest(email))
            .enqueue(object : Callback<Void> {
                override fun onResponse(call: Call<Void>, response: Response<Void>) {
                    val texto = if (response.isSuccessful) {
                        // El servidor responde igual aunque haya llegado al límite (3 por hora)
                        "Si la cuenta está pendiente, te llegará un enlace a $email (mira en spam). " +
                            "Máximo 3 por hora: si no llega, usa el último o espera un rato."
                    } else {
                        "No se pudo reenviar el enlace. Inténtalo más tarde."
                    }
                    Snackbar.make(vista, texto, Snackbar.LENGTH_LONG)
                        .apply { setTextMaxLines(4) }
                        .show()
                }

                override fun onFailure(call: Call<Void>, t: Throwable) {
                    Snackbar.make(vista, "No se pudo conectar con el servidor. Revisa tu conexión.",
                        Snackbar.LENGTH_LONG).show()
                }
            })
    }
}

package com.example.trackifyandroidstudio

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.lifecycleScope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/**
 * "Continuar con Google" compartido por LoginActivity y RegistroActivity:
 * 1. Credential Manager muestra el selector de cuentas y devuelve un ID token.
 * 2. Se manda al backend (POST /api/auth/google), que lo verifica y devuelve nuestro JWT.
 * 3. Se guarda la sesión y se entra al onboarding o a MainActivity, igual que el login normal.
 */
object GoogleAuthHelper {

    fun iniciarSesion(activity: AppCompatActivity, boton: MaterialButton, onError: (String) -> Unit) {
        val textoOriginal = boton.text
        boton.isEnabled = false
        boton.text = "Conectando con Google…"

        fun restaurarBoton() {
            boton.isEnabled = true
            boton.text = textoOriginal
        }

        val opcionGoogle = GetSignInWithGoogleOption.Builder(
            activity.getString(R.string.google_web_client_id)
        ).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(opcionGoogle)
            .build()

        activity.lifecycleScope.launch {
            val idToken = try {
                val resultado = CredentialManager.create(activity).getCredential(activity, request)
                val credencial = resultado.credential
                if (credencial is CustomCredential &&
                    credencial.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    GoogleIdTokenCredential.createFrom(credencial.data).idToken
                } else {
                    null
                }
            } catch (e: GetCredentialCancellationException) {
                // El usuario cerró el selector: no es un error
                restaurarBoton()
                return@launch
            } catch (e: NoCredentialException) {
                restaurarBoton()
                onError("No hay ninguna cuenta de Google disponible en el dispositivo")
                return@launch
            } catch (e: GetCredentialException) {
                restaurarBoton()
                onError("No se pudo iniciar sesión con Google")
                return@launch
            }

            if (idToken == null) {
                restaurarBoton()
                onError("No se pudo iniciar sesión con Google")
                return@launch
            }

            enviarAlServidor(activity, idToken, ::restaurarBoton, onError)
        }
    }

    private fun enviarAlServidor(
        activity: AppCompatActivity,
        idToken: String,
        restaurarBoton: () -> Unit,
        onError: (String) -> Unit
    ) {
        RetrofitClient.api.loginGoogle(GoogleLoginRequest(idToken)).enqueue(object : Callback<AuthResponse> {
            override fun onResponse(call: Call<AuthResponse>, response: Response<AuthResponse>) {
                restaurarBoton()
                val datos = response.body()
                if (!response.isSuccessful || datos == null) {
                    val rawError = response.errorBody()?.string()?.trim().orEmpty()
                    val legible = rawError.isNotBlank() && !rawError.startsWith("<") && !rawError.startsWith("{")
                    onError(if (legible) rawError else "No se ha podido entrar con Google. Inténtalo más tarde.")
                    return
                }

                val completado = datos.onboardingCompletado ?: false
                SessionManager(activity).guardarSesion(
                    token = datos.token,
                    nombre = datos.nombre.orEmpty(),
                    email = datos.email,
                    pais = datos.pais.orEmpty(),
                    biografia = datos.biografia.orEmpty(),
                    fotoUri = datos.fotoURL.orEmpty(),
                    onboardingCompletado = completado
                )

                val destino = if (completado) MainActivity::class.java else OnboardingActivity::class.java
                activity.startActivity(Intent(activity, destino).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                })
                activity.finish()
            }

            override fun onFailure(call: Call<AuthResponse>, t: Throwable) {
                restaurarBoton()
                onError("No se pudo conectar con el servidor. Revisa tu conexión.")
            }
        })
    }
}

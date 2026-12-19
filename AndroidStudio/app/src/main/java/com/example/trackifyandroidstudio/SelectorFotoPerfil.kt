package com.example.trackifyandroidstudio

import android.app.Activity
import android.view.View
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.snackbar.Snackbar

/**
 * Elegir la foto de perfil (selector de Android y después el encuadre), igual en Editar perfil y en la
 * bienvenida. Hay que crearlo como propiedad de la pantalla. Si se cancela o falla, no llama a [alElegir].
 */
class SelectorFotoPerfil(private val pantalla: AppCompatActivity, private val alElegir: (String) -> Unit) {

    private val encuadrar =
        pantalla.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
            val foto = resultado.data?.data
            if (resultado.resultCode == Activity.RESULT_OK && foto != null) {
                alElegir(foto.toString())
            } else if (resultado.resultCode == RecorteFotoActivity.RESULT_ERROR) {
                Snackbar.make(
                    pantalla.findViewById<View>(android.R.id.content),
                    "No se pudo abrir la foto. Prueba con otra.",
                    Snackbar.LENGTH_LONG
                ).show()
            }
        }

    private val elegir = pantalla.registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) encuadrar.launch(RecorteFotoActivity.intent(pantalla, uri))
    }

    fun abrir() = elegir.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
}

package com.example.trackifyandroidstudio

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

/** Deja libres la barra de estado, los botones de Android y el teclado. */
fun View.dejarSitioBarras() {
    ViewCompat.setOnApplyWindowInsetsListener(this) { vista, insets ->
        val margen = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
        vista.updatePadding(top = margen.top, bottom = margen.bottom)
        insets
    }
}

/** Pantalla con barra_titulo.xml: la flecha de volver la cierra. */
fun AppCompatActivity.prepararPantalla(contenido: View) {
    contenido.dejarSitioBarras()
    findViewById<View>(R.id.btnVolver).setOnClickListener { finish() }
}

/** ✕ y atrás hacen lo mismo en un formulario: [alCerrar], que pregunta si hay cambios. */
fun AppCompatActivity.prepararFormulario(alCerrar: () -> Unit) {
    findViewById<View>(R.id.contenidoFormulario).dejarSitioBarras()
    findViewById<View>(R.id.btnCerrar).setOnClickListener { alCerrar() }
    onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() = alCerrar()
    })
}

fun AppCompatActivity.preguntarDescartarCambios() {
    MaterialAlertDialogBuilder(this)
        .setTitle("¿Descartar los cambios?")
        .setMessage("Lo que has cambiado no se guardará.")
        .setNegativeButton("Seguir editando", null)
        .setPositiveButton("Descartar cambios") { _, _ -> finish() }
        .show()
        .marcarDestructivo()
}

/** Páginas de la web de Trackify (recuperar contraseña, privacidad) en el navegador. */
fun AppCompatActivity.abrirWeb(ruta: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RetrofitClient.BASE_URL + ruta)))
    } catch (_: ActivityNotFoundException) {
        Snackbar.make(
            findViewById(android.R.id.content), "No hay ningún navegador para abrir la página", Snackbar.LENGTH_LONG
        ).show()
    }
}

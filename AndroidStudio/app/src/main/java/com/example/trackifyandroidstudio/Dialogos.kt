package com.example.trackifyandroidstudio

import android.content.Context
import android.content.DialogInterface
import android.content.res.ColorStateList
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.updateLayoutParams
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Colores de los botones de los diálogos, iguales en toda la app. Se llaman con el diálogo ya
 * abierto (tras show()), porque antes los botones no existen.
 */

/** Rojo para el botón que hace perder algo (descartar, eliminar, cerrar sesión…). */
fun AlertDialog.marcarDestructivo(boton: Int = DialogInterface.BUTTON_POSITIVE): AlertDialog = apply {
    getButton(boton)?.setTextColor(ContextCompat.getColor(context, R.color.md_theme_error))
}

/** Antes de tirar la ruta sin guardar (desde Guardar ruta o desde la pestañita). */
fun confirmarDescartarRuta(context: Context, alDescartar: () -> Unit) {
    MaterialAlertDialogBuilder(context)
        .setTitle("¿Descartar la ruta?")
        .setMessage("Se perderán los datos grabados en esta salida. Esta acción no se puede deshacer.")
        .setNegativeButton("Cancelar", null)
        .setPositiveButton("Descartar ruta") { _, _ -> alDescartar() }
        .show()
        .marcarDestructivo()
}

/** Con menos tiempo que esto, al finalizar se pregunta si la ruta se descarta. */
private const val SEGUNDOS_RUTA_CORTA = 30L

fun esRutaCorta(segundos: Long) = segundos < SEGUNDOS_RUTA_CORTA

fun preguntarRutaCorta(context: Context, segundos: Long, alGuardar: () -> Unit, alDescartar: () -> Unit) {
    MaterialAlertDialogBuilder(context)
        .setTitle("¿Descartar la ruta?")
        .setMessage("La ruta dura solo ${Formato.enMarcha(segundos)}.")
        .setNegativeButton("Guardar") { _, _ -> alGuardar() }
        .setPositiveButton("Descartar") { _, _ -> alDescartar() }
        .show()
        .marcarDestructivo()
}

/** Con una ruta sin terminar hay cosas que no se pueden hacer: aquí se dice cuál y por qué. */
fun avisarRutaSinTerminar(context: Context, motivo: String) {
    MaterialAlertDialogBuilder(context)
        .setTitle("Tienes una ruta sin terminar")
        .setMessage(motivo)
        .setPositiveButton("Entendido", null)
        .show()
}

/** Botón relleno para la acción principal cuando hay tres opciones y cuesta distinguirlas. */
fun AlertDialog.marcarPrincipal(boton: Int = DialogInterface.BUTTON_POSITIVE): AlertDialog = apply {
    val principal = getButton(boton) as? MaterialButton ?: return@apply
    principal.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, R.color.md_theme_primary))
    principal.setTextColor(ContextCompat.getColor(context, R.color.md_theme_onPrimary))
    principal.updateLayoutParams<ViewGroup.MarginLayoutParams> {
        marginStart = (8 * context.resources.displayMetrics.density).toInt()
    }
}

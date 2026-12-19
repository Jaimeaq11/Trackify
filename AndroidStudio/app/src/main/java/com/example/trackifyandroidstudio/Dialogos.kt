package com.example.trackifyandroidstudio

import android.content.DialogInterface
import android.content.res.ColorStateList
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.updateLayoutParams
import com.google.android.material.button.MaterialButton

/**
 * Colores de los botones de los diálogos, iguales en toda la app. Se llaman con el diálogo ya
 * abierto (tras show()), porque antes los botones no existen.
 */

/** Rojo para el botón que hace perder algo (descartar, eliminar, cerrar sesión…). */
fun AlertDialog.marcarDestructivo(boton: Int = DialogInterface.BUTTON_POSITIVE): AlertDialog = apply {
    getButton(boton)?.setTextColor(ContextCompat.getColor(context, R.color.md_theme_error))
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

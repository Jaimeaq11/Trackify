package com.example.trackifyandroidstudio

import android.app.Activity
import android.view.View
import androidx.core.view.isVisible
import com.google.android.material.snackbar.Snackbar

/** En las pestañas, el aviso sale encima de la barra flotante en vez de taparla. */
fun Snackbar.encimaDeLaBarra(activity: Activity?): Snackbar = apply {
    val barra = activity?.findViewById<View>(R.id.miniRuta)?.takeIf { it.isVisible }
        ?: activity?.findViewById<View>(R.id.barraPestanas)?.takeIf { it.isVisible }
    barra?.let { anchorView = it }
}

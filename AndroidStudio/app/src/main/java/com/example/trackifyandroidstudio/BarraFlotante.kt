package com.example.trackifyandroidstudio

import android.app.Activity
import android.graphics.Color
import android.view.View
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import com.google.android.material.color.MaterialColors
import com.google.android.material.R as M

/**
 * Pantallas con el mapa o la foto arriba a sangre: los botones flotan encima y, al pasar de largo la imagen,
 * la barra coge fondo y enseña el título, para que el texto no se cruce con ellos.
 */
fun Activity.prepararBarraFlotante(raiz: View, scroll: NestedScrollView, imagen: View?, alVolver: () -> Unit) {
    val barra = findViewById<View>(R.id.barraFlotante)
    val titulo = findViewById<TextView>(R.id.tvTituloBarra)
    val fondo = MaterialColors.getColor(barra, M.attr.colorSurface)
    val margen = barra.paddingBottom
    findViewById<View>(R.id.btnVolver).setOnClickListener { alVolver() }

    ViewCompat.setOnApplyWindowInsetsListener(raiz) { _, insets ->
        val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        barra.updatePadding(top = barras.top + margen)
        scroll.updatePadding(bottom = barras.bottom)
        insets
    }

    if (imagen == null) return // la imagen no se desplaza: la barra se queda transparente

    fun ajustar() {
        val pasada = scroll.scrollY > 0 && scroll.scrollY >= imagen.height - barra.height
        barra.setBackgroundColor(if (pasada) fondo else Color.TRANSPARENT)
        titulo.animate().alpha(if (pasada) 1f else 0f).setDuration(120).start()
    }
    scroll.setOnScrollChangeListener(NestedScrollView.OnScrollChangeListener { _, _, _, _, _ -> ajustar() })
    barra.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> ajustar() }
}

fun Activity.tituloBarraFlotante(texto: String) {
    findViewById<TextView>(R.id.tvTituloBarra).text = texto
}

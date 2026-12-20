package com.example.trackifyandroidstudio

import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.DrawableRes
import com.google.android.material.button.MaterialButton

/** Rellena y enseña estado_vacio.xml: el mismo aspecto para "no hay nada" y "no se pudo cargar" en toda la app. */
fun View.pintarEstado(@DrawableRes icono: Int, titulo: String, texto: String, boton: String, alPulsar: () -> Unit) {
    findViewById<ImageView>(R.id.ivEstadoVacio).setImageResource(icono)
    findViewById<TextView>(R.id.tvTituloEstadoVacio).text = titulo
    findViewById<TextView>(R.id.tvTextoEstadoVacio).text = texto
    findViewById<MaterialButton>(R.id.btnEstadoVacio).apply {
        text = boton
        setOnClickListener { alPulsar() }
    }
    Animaciones.mostrar(this, true)
}

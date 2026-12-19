package com.example.trackifyandroidstudio

import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat

/** Rellena un dato de item_cifra.xml: todos se ven igual en estadísticas, detalle de ruta y motos. */
fun View.pintarCifra(nombre: String, valor: String) {
    findViewById<TextView>(R.id.tvCifraNombre).text = nombre
    findViewById<TextView>(R.id.tvCifraValor).text = valor
}

/** Mayor tumbada a cada lado: "← 41,5°" y "38,0° →", con el color de la inclinación. */
fun pintarLados(izquierda: View, derecha: View, gradosIzquierda: Double, gradosDerecha: Double) {
    izquierda.pintarCifra("Tumbada izquierda", "← ${Formato.inclinacion(gradosIzquierda)}")
    derecha.pintarCifra("Tumbada derecha", "${Formato.inclinacion(gradosDerecha)} →")
    listOf(izquierda to gradosIzquierda, derecha to gradosDerecha).forEach { (vista, grados) ->
        vista.findViewById<TextView>(R.id.tvCifraValor).apply {
            setTextColor(ContextCompat.getColor(context, R.color.md_theme_primary))
            contentDescription = Formato.inclinacion(grados) // sin leer la flecha en voz alta
        }
    }
}

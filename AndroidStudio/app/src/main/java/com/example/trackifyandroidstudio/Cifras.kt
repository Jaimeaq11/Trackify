package com.example.trackifyandroidstudio

import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.view.View
import android.widget.TextView

private val UNIDADES = Regex("""(?<= )(km/h|km|min|h|s|cc|CV)(?= |$)""")

/** El número manda: las unidades van a la mitad de tamaño ("84,6 km", "1 h 32 min"). */
fun conUnidadPequena(valor: String): CharSequence = SpannableString(valor).apply {
    UNIDADES.findAll(valor).forEach {
        setSpan(RelativeSizeSpan(0.55f), it.range.first, it.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
}

/**
 * Rellena un dato de item_cifra.xml: todos se ven igual en Grabar, detalle de ruta, Datos y motos.
 * En una fila con izquierda y derecha, [alineacion] pega cada dato a su lado de la pantalla.
 * [detalle] es una línea pequeña debajo ("Total 3 h 10"); sin él no ocupa sitio.
 */
fun View.pintarCifra(
    nombre: String, valor: String, alineacion: Int = View.TEXT_ALIGNMENT_VIEW_START, detalle: String? = null
) {
    findViewById<TextView>(R.id.tvCifraNombre).apply {
        text = nombre
        textAlignment = alineacion
    }
    findViewById<TextView>(R.id.tvCifraValor).apply {
        text = conUnidadPequena(valor)
        textAlignment = alineacion
    }
    findViewById<TextView?>(R.id.tvCifraDetalle)?.apply {
        text = detalle
        textAlignment = alineacion
        visibility = if (detalle == null) View.GONE else View.VISIBLE
    }
}

/** Mayor inclinación a cada lado, cada una pegada a su lado de la pantalla. */
fun pintarLados(izquierda: View, derecha: View, gradosIzquierda: Double, gradosDerecha: Double) {
    izquierda.pintarCifra("Máx. izquierda", Formato.inclinacion(gradosIzquierda))
    derecha.pintarCifra("Máx. derecha", Formato.inclinacion(gradosDerecha), View.TEXT_ALIGNMENT_VIEW_END)
}

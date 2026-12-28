package com.example.trackifyandroidstudio

import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.view.View
import android.widget.TextView
import androidx.core.view.isInvisible
import androidx.core.view.isVisible

private val UNIDADES = Regex("""(?<= )(km/h|km|min|h|s|cc|CV|curvas?)(?= |$)""")

/** El número manda: las unidades van a la mitad de tamaño ("84,6 km", "1 h 32 min"). */
fun conUnidadPequena(valor: String): CharSequence = SpannableString(valor).apply {
    UNIDADES.findAll(valor).forEach {
        setSpan(RelativeSizeSpan(0.55f), it.range.first, it.range.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
}

/**
 * Rellena un dato de item_cifra.xml: todos se ven igual en Grabar, detalle de ruta, Datos y motos.
 * En una fila con izquierda y derecha, [alineacion] pega cada dato a su lado de la pantalla.
 */
fun View.pintarCifra(nombre: String, valor: String, alineacion: Int = View.TEXT_ALIGNMENT_VIEW_START) {
    findViewById<TextView>(R.id.tvCifraNombre).apply {
        text = nombre
        textAlignment = alineacion
    }
    findViewById<TextView>(R.id.tvCifraValor).apply {
        text = conUnidadPequena(valor)
        textAlignment = alineacion
    }
}

/** Rellena una rejilla en orden; las casillas que sobran dejan su hueco, para que las columnas no se muevan. */
fun pintarCifras(casillas: List<View>, datos: List<Pair<String, String>>) = casillas.forEachIndexed { i, casilla ->
    val dato = datos.getOrNull(i)
    casilla.isInvisible = dato == null
    dato?.let { (nombre, valor) -> casilla.pintarCifra(nombre, valor) }
}

/** En marcha, parado y total, los tres iguales. Solo se ve si hubo paradas; devuelve si las hubo. */
fun View.pintarTiempos(enMarcha: Long, total: Long?): Boolean {
    val tiempos = Formato.tiemposConParadas(enMarcha, total)
    isVisible = tiempos != null
    tiempos?.let { (marcha, parado, suma) ->
        findViewById<View>(R.id.tiempoEnMarcha).pintarCifra("En marcha", marcha)
        findViewById<View>(R.id.tiempoParado).pintarCifra("Parado", parado)
        findViewById<View>(R.id.tiempoTotal).pintarCifra("Total", suma)
    }
    return tiempos != null
}

/** Mayor inclinación a cada lado, cada una pegada a su lado de la pantalla. */
fun pintarLados(izquierda: View, derecha: View, gradosIzquierda: Double, gradosDerecha: Double) {
    izquierda.pintarCifra("Máx. izquierda", Formato.inclinacion(gradosIzquierda))
    derecha.pintarCifra("Máx. derecha", Formato.inclinacion(gradosDerecha), View.TEXT_ALIGNMENT_VIEW_END)
}

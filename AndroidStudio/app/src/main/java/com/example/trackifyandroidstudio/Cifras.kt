package com.example.trackifyandroidstudio

import android.content.res.ColorStateList
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isInvisible
import androidx.core.widget.TextViewCompat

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

/** Una fila de la tarjeta Recorrido: su tema y uno o dos datos con su nombre. */
class FilaRecorrido(val tema: String, vararg val datos: Pair<String, String>)

/** Rellena tarjeta_recorrido.xml: los kilómetros en grande y una fila por tema. */
fun View.pintarRecorrido(km: Double, filas: List<FilaRecorrido>) {
    findViewById<TextView>(R.id.tvRecorridoKm).text = conUnidadPequena(Formato.distancia(km))
    val contenedor = findViewById<ViewGroup>(R.id.filasRecorrido)
    contenedor.removeAllViews()
    filas.forEach { fila ->
        val vista = LayoutInflater.from(context).inflate(R.layout.fila_recorrido, contenedor, false)
        vista.findViewById<TextView>(R.id.tvFilaNombre).text = fila.tema
        val casillas = listOf<View>(vista.findViewById(R.id.filaDato1), vista.findViewById(R.id.filaDato2))
        pintarCifras(casillas, fila.datos.toList())
        casillas.forEach { it.findViewById<TextView>(R.id.tvCifraValor).encogerSiNoCabe() }
        contenedor.addView(vista)
    }
}

/** Con la letra del sistema grande, una cifra larga se hace algo más pequeña en vez de cortarse. */
private fun TextView.encogerSiNoCabe() {
    val maximo = textSize.toInt()
    TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(this, maximo / 2, maximo, 1, TypedValue.COMPLEX_UNIT_PX)
}

/** Tiempo en marcha y, solo si hubo paradas, el total. */
fun filaTiempo(enMarcha: Long, total: Long?) = FilaRecorrido(
    "Tiempo",
    *listOfNotNull(
        "En marcha" to Formato.duracionCorta(enMarcha),
        Formato.totalConParadas(enMarcha, total)?.let { "Total" to it }
    ).toTypedArray()
)

/** Rellena tarjeta_inclinacion.xml. */
fun View.pintarInclinacion(izquierda: Double, derecha: Double) {
    findViewById<View>(R.id.ladoIzquierda).pintarLado(izquierda, aLaIzquierda = true)
    findViewById<View>(R.id.ladoDerecha).pintarLado(derecha, aLaIzquierda = false)
}

private fun View.pintarLado(grados: Double, aLaIzquierda: Boolean) {
    findViewById<MotoInclinadaView>(R.id.motoLado).pintar(grados, aLaIzquierda)
    findViewById<TextView>(R.id.tvLadoGrados).text = Formato.maxima(grados)
    findViewById<TextView>(R.id.tvLadoNombre).text = if (aLaIzquierda) "Izquierda" else "Derecha"
}

/** El punto de color que acompaña a unos grados. */
fun View.pintarColorTumbada(grados: Double) {
    backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, MapaRutaHelper.colorPorTumbada(grados)))
}

/** Rellena item_curva.xml. */
fun View.pintarCurva(curva: Curva, alTocar: () -> Unit) {
    findViewById<View>(R.id.puntoCurva).pintarColorTumbada(curva.grados)
    findViewById<TextView>(R.id.tvCurvaGrados).text = Formato.gradosEnteros(curva.grados)
    findViewById<TextView>(R.id.tvCurvaLado).text = if (curva.izquierda) "Izquierda" else "Derecha"
    findViewById<TextView>(R.id.tvCurvaDatos).text =
        "${Formato.velocidad(curva.velocidad)}, en el km ${Formato.kilometro(curva.km)}"
    setOnClickListener { alTocar() }
}

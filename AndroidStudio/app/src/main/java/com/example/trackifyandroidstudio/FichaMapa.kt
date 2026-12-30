package com.example.trackifyandroidstudio

import kotlin.math.hypot

/** Un rectángulo del mapa en píxeles. Sin nada de Android, para poder probarlo. */
data class Caja(val izquierda: Float, val arriba: Float, val derecha: Float, val abajo: Float) {
    fun toca(otra: Caja) =
        izquierda < otra.derecha && otra.izquierda < derecha && arriba < otra.abajo && otra.arriba < abajo

    fun contiene(otra: Caja) =
        otra.izquierda >= izquierda && otra.arriba >= arriba && otra.derecha <= derecha && otra.abajo <= abajo
}

/** De qué lado del punto queda la ficha. */
enum class LadoFicha { DERECHA, IZQUIERDA, ABAJO, ARRIBA }

/** Dónde va la ficha, contando desde su punto: así lo sigue mientras se mueve el mapa. */
data class SitioFicha(val lado: LadoFicha, val dx: Float, val dy: Float)

/**
 * Busca el hueco más cercano al punto ([x], [y]) donde la ficha no pise la trazada, para poder tocarla entera. Si no hay
 * ninguno, el que menos trazada tape. Va siempre dentro de [zona] y sin pisar [ocupado]; null si no cabe de ninguna forma.
 * [distancias], de menos a más, y [aire] es lo que se deja a los lados de la línea. [actual] se queda si sigue valiendo.
 */
fun sitioParaFicha(
    x: Float, y: Float, ancho: Float, alto: Float,
    distancias: List<Float>, aire: Float,
    zona: Caja, ocupado: List<Caja>,
    puntos: List<Pair<Float, Float>>, cortes: List<Boolean>,
    actual: SitioFicha? = null
): SitioFicha? {
    val opciones = listOfNotNull(actual) + distancias.flatMap { d ->
        CORRIDAS.flatMap { parte ->
            LadoFicha.values().map { lado ->
                when (lado) {
                    LadoFicha.DERECHA -> SitioFicha(lado, d, -alto * parte)
                    LadoFicha.IZQUIERDA -> SitioFicha(lado, -d - ancho, -alto * parte)
                    LadoFicha.ABAJO -> SitioFicha(lado, -ancho * parte, d)
                    LadoFicha.ARRIBA -> SitioFicha(lado, -ancho * parte, -d - alto)
                }
            }
        }
    }
    var mejor: SitioFicha? = null
    var menos = Float.MAX_VALUE
    for (opcion in opciones) {
        val caja = Caja(x + opcion.dx, y + opcion.dy, x + opcion.dx + ancho, y + opcion.dy + alto)
        if (!zona.contiene(caja) || ocupado.any(caja::toca)) continue
        val tapado = trazadaDentro(
            Caja(caja.izquierda - aire, caja.arriba - aire, caja.derecha + aire, caja.abajo + aire), puntos, cortes
        )
        if (tapado == 0f) return opcion
        if (tapado < menos) {
            menos = tapado
            mejor = opcion
        }
    }
    return mejor
}

/** Qué parte de la ficha queda antes del punto: centrada, un poco corrida o del todo en diagonal. */
private val CORRIDAS = listOf(0.5f, 0.25f, 0.75f, 0f, 1f, -0.4f, 1.4f)

/** Cuánta trazada, en píxeles, cae dentro de [caja]. */
private fun trazadaDentro(caja: Caja, puntos: List<Pair<Float, Float>>, cortes: List<Boolean>): Float {
    var total = 0f
    for (i in 1 until puntos.size) {
        if (cortes[i]) continue
        val (ax, ay) = puntos[i - 1]
        val (bx, by) = puntos[i]
        // Lo que se queda entre los dos lados y, de eso, lo que se queda entre arriba y abajo
        val enX = tramoEntre(ax, bx, caja.izquierda, caja.derecha) ?: continue
        val enY = tramoEntre(ay, by, caja.arriba, caja.abajo) ?: continue
        val parte = minOf(enX.second, enY.second) - maxOf(enX.first, enY.first)
        if (parte > 0f) total += parte * hypot(bx - ax, by - ay)
    }
    return total
}

/** De qué parte a qué parte (0 a 1) del camino de [a] a [b] se está entre [minimo] y [maximo]; null si nunca. */
private fun tramoEntre(a: Float, b: Float, minimo: Float, maximo: Float): Pair<Float, Float>? {
    if (a == b) return if (a in minimo..maximo) 0f to 1f else null
    val uno = (minimo - a) / (b - a)
    val otro = (maximo - a) / (b - a)
    val desde = maxOf(0f, minOf(uno, otro))
    val hasta = minOf(1f, maxOf(uno, otro))
    return if (desde < hasta) desde to hasta else null
}

/**
 * El punto de la trazada que se ha tocado en (x, y), o null si se ha tocado a más de [radio]. Se mide a la línea y no
 * solo a los puntos: con mucho zoom, entre uno y otro hay sitio de sobra. [cortes] son los que no se unen con el anterior.
 */
fun puntoTocado(puntos: List<Pair<Float, Float>>, cortes: List<Boolean>, x: Float, y: Float, radio: Float): Int? {
    var mejor: Int? = null
    var menor = radio
    puntos.forEachIndexed { i, (bx, by) ->
        val (ax, ay) = if (i == 0 || cortes[i]) bx to by else puntos[i - 1]
        val largo = (bx - ax) * (bx - ax) + (by - ay) * (by - ay)
        val parte = if (largo == 0f) 1f else (((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / largo).coerceIn(0f, 1f)
        val distancia = hypot(x - (ax + parte * (bx - ax)), y - (ay + parte * (by - ay)))
        if (distancia < menor || (mejor == null && distancia <= radio)) {
            menor = distancia
            mejor = if (parte < 0.5f) i - 1 else i
        }
    }
    return mejor
}

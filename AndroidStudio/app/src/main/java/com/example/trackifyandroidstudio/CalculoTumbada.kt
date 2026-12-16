package com.example.trackifyandroidstudio

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.sqrt

/**
 * Tumbada a partir de la velocidad (GPS) y del giro (giróscopo), sin calibrar:
 *
 *   tan(tumbada) = v · ω / g   con ω el giro alrededor de la vertical de verdad.
 *
 * El móvil va tumbado con la moto, así que el giro que ve sobre la gravedad aparente es
 * ω' = ω · cos(tumbada), y entonces sin(tumbada) = v · ω' / g. Da igual cómo esté colocado
 * (manillar, bolsillo, chaqueta) porque se proyecta sobre la gravedad que él mismo ve.
 */
object CalculoTumbada {
    const val G = 9.81

    /** Por debajo de ~10 km/h el ruido manda: la tumbada se da como 0. */
    const val VELOCIDAD_MIN_MS = 2.8

    /**
     * Giro alrededor de la vertical (rad/s): el del giróscopo proyectado sobre la gravedad.
     * En Android la gravedad apunta hacia arriba y el giro es positivo en sentido antihorario,
     * así que una curva a la derecha da un valor negativo.
     */
    fun giroVertical(giro: FloatArray, gravedad: FloatArray): Double {
        val modulo = sqrt((gravedad[0] * gravedad[0] + gravedad[1] * gravedad[1] + gravedad[2] * gravedad[2]).toDouble())
        if (modulo < 1e-6) return 0.0
        return (giro[0] * gravedad[0] + giro[1] * gravedad[1] + giro[2] * gravedad[2]) / modulo
    }

    /** Tumbada en grados con signo: derecha positiva, izquierda negativa (como el ESP32). */
    fun tumbadaGrados(velocidadMs: Double, giroVerticalRadS: Double): Double {
        if (velocidadMs < VELOCIDAD_MIN_MS) return 0.0
        val seno = (-velocidadMs * giroVerticalRadS / G).coerceIn(-1.0, 1.0)
        val grados = Math.toDegrees(asin(seno))
        return if (grados.isFinite()) grados else 0.0
    }
}

/**
 * El giróscopo nunca marca 0 exacto aunque esté quieto. Con la moto parada se mide ese error
 * (la media de las muestras) y se resta a cada lectura.
 */
class CorreccionGiro {
    private val suma = DoubleArray(3)
    private var muestras = 0

    fun muestra(giro: FloatArray, parado: Boolean) {
        if (!parado) return
        for (i in 0..2) suma[i] += giro[i].toDouble()
        muestras++
    }

    fun corregir(giro: FloatArray): FloatArray {
        if (muestras == 0) return giro.copyOf()
        return FloatArray(3) { i -> (giro[i] - suma[i] / muestras).toFloat() }
    }
}

/** El valor con más magnitud (con su signo) de cada ventana de 2 s, como hace el firmware. */
class PicoVentana(val ventanaMs: Long = 2000) {
    private var inicioMs: Long? = null
    private var pico = 0.0

    fun registrar(valor: Double, ahoraMs: Long): Double {
        val inicio = inicioMs
        if (inicio == null || ahoraMs - inicio >= ventanaMs) {
            inicioMs = ahoraMs
            pico = valor
        } else if (abs(valor) > abs(pico)) {
            pico = valor
        }
        return pico
    }
}

/** Suaviza una señal con ruido: cada valor nuevo pesa [alfa]. */
class FiltroPasoBajo(val alfa: Double) {
    private var valor: Double? = null

    fun filtrar(nuevo: Double): Double {
        val anterior = valor ?: nuevo
        return (anterior + alfa * (nuevo - anterior)).also { valor = it }
    }
}

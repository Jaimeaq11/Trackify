package com.example.trackifyandroidstudio

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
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
        // Con la moto parada pero el móvil en la mano, lo que gira es el móvil: eso no es error
        if (!parado || giro.any { abs(it) > GIRO_QUIETO_RAD_S }) return
        for (i in 0..2) suma[i] += giro[i].toDouble()
        muestras++
    }

    fun corregir(giro: FloatArray): FloatArray {
        if (muestras == 0) return giro.copyOf()
        return FloatArray(3) { i -> (giro[i] - suma[i] / muestras).toFloat() }
    }

    private companion object {
        const val GIRO_QUIETO_RAD_S = 0.05f // ~3 °/s
    }
}

/**
 * De los giros y el GPS a una tumbada creíble. La misma cuenta que el firmware (Todov2.ino):
 *
 *  1. Mediana de medio segundo y suavizado: un bache dura un instante y una curva dura segundos. La fórmula
 *     multiplica el ruido por la velocidad, así que cuanto más rápido, más se suaviza (y más largas son las curvas).
 *  2. Cuando el GPS lleva unos segundos viendo recta, el giro que siga marcando el sensor es error suyo y se va
 *     restando (si no, a 120 km/h un error de 4 °/s ya son 14°). En curva no se aprende: el GPS va ~1 s por detrás.
 *  3. No pasa de lo que ha visto el GPS en los últimos segundos más [MARGEN_GPS_GRADOS], ni de [TUMBADA_MAX_GRADOS].
 */
class EstimadorTumbada {
    private val ventana = ArrayDeque<Pair<Long, Double>>()
    private val suavizado = FiltroTiempo()

    private var sumaGiro = 0.0
    private var muestrasGiro = 0

    private var rumboAnterior: Double? = null
    private var rumboAnteriorMs = 0L
    private var error = 0.0
    private var comparaciones = 0
    /** Las tres últimas tumbadas del GPS: entre curva y curva cambia mucho y llega tarde. */
    private var tumbadasGps = emptyList<Double>()
    private var tumbadaGpsMs = 0L

    /**
     * Dato del GPS (1 por segundo). [rumboGrados] null si no lo da. El giro se saca con la hora de la medida
     * ([medidoMs]), no con la de llegada: si el móvil se atasca llegan dos casi juntos y 1° parecería un curvón.
     */
    fun gps(rumboGrados: Double?, velocidadMs: Double, ahoraMs: Long, medidoMs: Long = ahoraMs) {
        val anterior = rumboAnterior
        val segundos = (medidoMs - rumboAnteriorMs) / 1000.0
        val giroMedio = if (muestrasGiro > 0) sumaGiro / muestrasGiro else null
        sumaGiro = 0.0
        muestrasGiro = 0
        if (rumboGrados == null || velocidadMs < VELOCIDAD_RUMBO_MS) {
            rumboAnterior = null // despacio el rumbo del GPS no significa nada
            tumbadasGps = emptyList()
            return
        }
        rumboAnterior = rumboGrados
        rumboAnteriorMs = medidoMs
        if (anterior == null || segundos <= 0.0 || segundos > RUMBO_CADUCADO_MS / 1000.0) return

        val cambio = ((rumboGrados - anterior + 540.0) % 360.0) - 180.0
        val giroGps = Math.toRadians(cambio) / segundos // a la derecha, positivo
        val tumbada = atan(velocidadMs * giroGps / CalculoTumbada.G)
        if (abs(Math.toDegrees(tumbada)) > TUMBADA_MAX_GRADOS) return // salto del GPS

        tumbadasGps = (tumbadasGps + Math.toDegrees(tumbada)).takeLast(3)
        tumbadaGpsMs = ahoraMs
        if (giroMedio != null && tumbadasGps.size == 3 && tumbadasGps.all { abs(it) < RECTA_GRADOS }) {
            val peso = maxOf(segundos / TAU_ERROR_S, 1.0 / (comparaciones + 4))
            comparaciones++
            val esperado = -giroGps * cos(tumbada)
            error = (error + peso * (giroMedio - esperado - error)).coerceIn(-ERROR_MAX_RAD_S, ERROR_MAX_RAD_S)
        }
    }

    /** Cada lectura del giróscopo, ya proyectada sobre la gravedad. Devuelve la tumbada en grados. */
    fun giro(giroVertical: Double, velocidadMs: Double, ahoraMs: Long): Double {
        ventana.addLast(ahoraMs to giroVertical)
        while (ahoraMs - ventana.first().first > VENTANA_MEDIANA_MS) ventana.removeFirst()
        val mediana = ventana.map { it.second }.sorted()[ventana.size / 2]
        sumaGiro += mediana
        muestrasGiro++
        val tau = TAU_GIRO_S * (velocidadMs / VELOCIDAD_TAU_MS).let { it * it }.coerceIn(1.0, TAU_GIRO_MAX_S / TAU_GIRO_S)
        val giro = suavizado.filtrar(mediana, ahoraMs, tau) - error

        var grados = CalculoTumbada.tumbadaGrados(velocidadMs, giro)
        if (velocidadMs < CalculoTumbada.VELOCIDAD_MIN_MS) return 0.0
        if (tumbadasGps.isNotEmpty() && ahoraMs - tumbadaGpsMs < RUMBO_CADUCADO_MS) {
            // Hacia los dos lados: en curvas enlazadas el GPS todavía ve la anterior
            val limite = tumbadasGps.maxOf { abs(it) } + MARGEN_GPS_GRADOS
            grados = grados.coerceIn(-limite, limite)
        }
        return grados.coerceIn(-TUMBADA_MAX_GRADOS, TUMBADA_MAX_GRADOS)
    }

    companion object {
        const val VENTANA_MEDIANA_MS = 500L
        const val TAU_GIRO_S = 0.2              // hasta VELOCIDAD_TAU_MS; de ahí sube con la velocidad al cuadrado
        const val VELOCIDAD_TAU_MS = 15.0       // 54 km/h
        const val TAU_GIRO_MAX_S = 1.2
        const val RECTA_GRADOS = 8.0
        const val TAU_ERROR_S = 10.0
        const val ERROR_MAX_RAD_S = 0.26        // ~15 °/s
        const val VELOCIDAD_RUMBO_MS = 5.5      // ~20 km/h
        const val RUMBO_CADUCADO_MS = 2500L
        const val MARGEN_GPS_GRADOS = 15.0
        const val TUMBADA_MAX_GRADOS = 55.0     // más que esto en carretera es un error de medida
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

/**
 * Suaviza una señal con ruido: tarda unos tauS segundos en seguir un cambio, lleguen los datos
 * al ritmo que lleguen (cada móvil manda los sensores a una velocidad distinta).
 */
class FiltroTiempo {
    private var valor: Double? = null
    private var anteriorMs = 0L

    fun filtrar(nuevo: Double, ahoraMs: Long, tauS: Double): Double {
        val anterior = valor
        val dt = (ahoraMs - anteriorMs).coerceAtLeast(0L) / 1000.0
        anteriorMs = ahoraMs
        return (if (anterior == null) nuevo else anterior + dt / (tauS + dt) * (nuevo - anterior)).also { valor = it }
    }
}

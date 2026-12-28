package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/** Rutas simuladas: giróscopo a 50 lecturas/s con ruido y GPS a 1 dato/s con un segundo de retraso. */
class EstimadorTumbadaTest {

    private class Resultado(val real: List<Double>, val medida: List<Double>) {
        fun max(desdeS: Int = 0) = medida.drop(desdeS * 50).maxOf { abs(it) }
        fun errorMedio(desdeS: Int = 0) =
            real.zip(medida).drop(desdeS * 50).map { (r, m) -> abs(r - m) }.average()
    }

    /** [real] y [golpe] (°/s) en función del segundo; [errorGiro] en °/s; [errorRumbo] (°) y [retrasoMs] (lo que tarda en llegar) de cada dato del GPS. */
    private fun simular(
        segundos: Int, kmh: Double, errorGiro: Double = 0.0, ruido: Double = 0.0,
        golpe: (Double) -> Double = { 0.0 }, conGps: Boolean = true,
        errorRumbo: (Int) -> Double = { 0.0 }, retrasoMs: (Int) -> Long = { 0 }, real: (Double) -> Double
    ): Resultado {
        val azar = Random(1)
        val v = kmh / 3.6
        val e = EstimadorTumbada()
        val rumbos = mutableListOf(350.0) // cruza el norte
        val pendientes = mutableListOf<Triple<Long, Double, Long>>() // llega, rumbo, medido
        val medidas = mutableListOf<Double>()
        val reales = mutableListOf<Double>()
        for (i in 0 until segundos * 50) {
            val s = i / 50.0
            val tumbada = Math.toRadians(real(s))
            val giro = CalculoTumbada.G * tan(tumbada) / v // rad/s, a la derecha
            rumbos += (rumbos.last() + Math.toDegrees(giro) / 50 + 360) % 360
            if (conGps && i % 50 == 0) {
                val rumbo = (rumbos[maxOf(0, i - 50)] + errorRumbo(i / 50) + 360) % 360
                pendientes += Triple(i * 20L + retrasoMs(i / 50), rumbo, i * 20L)
            }
            while (pendientes.isNotEmpty() && pendientes.first().first <= i * 20L) {
                val (llega, rumbo, medido) = pendientes.removeAt(0)
                e.gps(rumbo, v, llega, medido)
            }
            val sucio = errorGiro + ruido * azar.nextGaussian() + golpe(s)
            medidas += e.giro(-giro * cos(tumbada) + Math.toRadians(sucio), v, i * 20L)
            reales += real(s)
        }
        return Resultado(reales, medidas)
    }

    @Test
    fun enRectaConVibracionYBachesNoSeInclina() {
        // Un golpe fuerte (60 °/s, 0,15 s) cada 3 s a 125 km/h: antes esto daba 90°
        val r = simular(60, 125.0, ruido = 8.0, golpe = { if (it % 3 < 0.15) 60.0 else 0.0 }) { 0.0 }
        assertTrue("máxima ${r.max(5)}", r.max(5) < 10.0)
    }

    @Test
    fun dosDatosDelGpsQueLleganJuntosNoSubenElTope() {
        // Ruta 74: 46,8° en recta a 111 km/h. Si el móvil se atasca, el dato del segundo 13 llega casi a la vez
        // que el del 14, y 1° de ruido en el rumbo parece un curvón mientras el móvil también se mueve
        val r = simular(30, 111.0, golpe = { if (it in 10.0..16.0) (if (it % 4 < 2) 40.0 else -40.0) else 0.0 },
            errorRumbo = { if (it == 13) 1.0 else 0.0 }, retrasoMs = { if (it == 13) 920 else 0 }) { 0.0 }
        assertTrue("máxima ${r.max()}", r.max() < 20.0)
    }

    @Test
    fun elErrorDelSensorSeVaCorrigiendoConElGps() {
        // Calibrado mal en marcha: 5 °/s de más. Sin corregir serían 18° en recta a 120 km/h
        val r = simular(60, 120.0, errorGiro = 5.0, ruido = 3.0) { 0.0 }
        assertTrue("máxima ${r.max(30)}", r.max(30) < 5.0)
    }

    @Test
    fun unaCurvaLargaMarcaSuInclinacion() {
        val r = simular(30, 80.0, ruido = 5.0) { if (it in 10.0..18.0) 35.0 * sin((it - 10) / 8 * PI) else 0.0 }
        assertEquals(35.0, r.max(), 4.0)
        assertTrue("error ${r.errorMedio()}", r.errorMedio() < 4.0)
    }

    @Test
    fun lasCurvasEnlazadasNoSePierden() {
        // De 35° a un lado a 35° al otro cada 3 s
        val r = simular(60, 70.0, ruido = 5.0) { 35 * sin(it / 6 * 2 * PI) }
        assertEquals(35.0, r.max(10), 5.0)
        // El suavizado la retrasa algo más de medio segundo: eso es casi todo el error
        assertTrue("error ${r.errorMedio(10)}", r.errorMedio(10) < 14.0)
    }

    @Test
    fun unaCurvaRapidaTampocoSePierde() {
        // 110 km/h, curva de 6 s a 25°
        val r = simular(30, 110.0, ruido = 8.0) { if (it in 10.0..16.0) 25.0 * sin((it - 10) / 6 * PI) else 0.0 }
        assertEquals(25.0, r.max(5), 5.0)
    }

    @Test
    fun sinRumboDelGpsSigueMidiendoConElGiroscopo() {
        val r = simular(20, 60.0, conGps = false) { 30.0 }
        assertEquals(30.0, r.medida.last(), 0.5)
    }

    @Test
    fun despacioEsCeroYNuncaPasaDelTope() {
        val e = EstimadorTumbada()
        assertEquals(0.0, e.giro(-3.0, 2.0, 0), 0.0)
        assertEquals(EstimadorTumbada.TUMBADA_MAX_GRADOS, e.giro(-3.0, 30.0, 20), 0.0)
    }
}

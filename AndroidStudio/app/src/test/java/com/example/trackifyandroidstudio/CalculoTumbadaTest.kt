package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Test

/** Tumbada con el giróscopo del móvil: sin(tumbada) = v · ω' / g. */
class CalculoTumbadaTest {

    @Test
    fun curvaA45GradosALaDerecha() {
        // Giro real ω = g·tan45°/v = 0,4905 rad/s; el móvil, tumbado, ve ω' = −ω·cos45° = −0,3468
        assertEquals(45.0, CalculoTumbada.tumbadaGrados(20.0, -0.3468), 0.2)
    }

    @Test
    fun curvaALaIzquierdaEsNegativa() {
        assertEquals(-45.0, CalculoTumbada.tumbadaGrados(20.0, 0.3468), 0.2)
    }

    @Test
    fun sinVelocidadLaTumbadaEsCero() {
        assertEquals(0.0, CalculoTumbada.tumbadaGrados(0.0, -0.5), 0.0)
        assertEquals(0.0, CalculoTumbada.tumbadaGrados(2.0, -0.5), 0.0)
    }

    @Test
    fun cocienteFueraDeRangoNoDaNaN() {
        assertEquals(90.0, CalculoTumbada.tumbadaGrados(40.0, -5.0), 1e-9)
    }

    @Test
    fun giroVerticalNoDependeDeComoEsteElMovil() {
        assertEquals(-0.3, CalculoTumbada.giroVertical(floatArrayOf(0f, 0f, -0.3f), floatArrayOf(0f, 0f, 9.81f)), 1e-6)
        assertEquals(-0.3, CalculoTumbada.giroVertical(floatArrayOf(-0.3f, 0f, 0f), floatArrayOf(9.81f, 0f, 0f)), 1e-6)
    }

    @Test
    fun giroVerticalSinGravedadEsCero() {
        assertEquals(0.0, CalculoTumbada.giroVertical(floatArrayOf(0.3f, 0f, 0f), floatArrayOf(0f, 0f, 0f)), 0.0)
    }

    @Test
    fun correccionRestaElErrorEnReposo() {
        val c = CorreccionGiro()
        repeat(10) { c.muestra(floatArrayOf(0.01f, 0f, 0f), parado = true) }
        c.muestra(floatArrayOf(0.5f, 0f, 0f), parado = false) // en marcha no cuenta

        assertEquals(0.30, c.corregir(floatArrayOf(0.31f, 0f, 0f))[0].toDouble(), 1e-6)
    }

    @Test
    fun sinMuestrasEnReposoNoCorrige() {
        assertEquals(0.31, CorreccionGiro().corregir(floatArrayOf(0.31f, 0f, 0f))[0].toDouble(), 1e-6)
    }

    @Test
    fun picoVentanaConservaSignoYSeReinicia() {
        val p = PicoVentana()
        assertEquals(-20.0, p.registrar(-20.0, 0), 0.0)
        assertEquals(-20.0, p.registrar(15.0, 500), 0.0)
        assertEquals(-35.0, p.registrar(-35.0, 1000), 0.0)
        assertEquals(5.0, p.registrar(5.0, 2100), 0.0)
    }

    @Test
    fun conElMovilEnLaManoNoSeAprendeElGiroDeLaMano() {
        val c = CorreccionGiro()
        repeat(10) { c.muestra(floatArrayOf(0.01f, 0f, 0f), parado = true) }
        repeat(10) { c.muestra(floatArrayOf(0.8f, 0f, 0f), parado = true) }
        assertEquals(0.30, c.corregir(floatArrayOf(0.31f, 0f, 0f))[0].toDouble(), 1e-6)
    }

    @Test
    fun elSuavizadoNoDependeDelRitmoDeLosDatos() {
        fun trasUnSegundo(cadaMs: Long): Double {
            val f = FiltroTiempo()
            f.filtrar(0.0, 0, 1.0)
            return (cadaMs..1000L step cadaMs).map { f.filtrar(10.0, it, 1.0) }.last()
        }
        assertEquals(trasUnSegundo(20), trasUnSegundo(5), 0.1)
    }
}

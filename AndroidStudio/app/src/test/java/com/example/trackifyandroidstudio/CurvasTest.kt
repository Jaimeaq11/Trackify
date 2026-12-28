package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurvasTest {

    private val sinGps = 99.0

    /** Un punto cada 111 m; el signo es el lado (izquierda positiva) y la velocidad, 60 + su posición. */
    private fun curvas(vararg grados: Double, conLado: Boolean = true) = curvasDe(recorridoDe(grados.mapIndexed { i, g ->
        if (g == sinGps) PuntoResponse(0.0, 0.0, 0.0, 0.0)
        else PuntoResponse(37 + i / 1000.0, -6.0, 60.0 + i, kotlin.math.abs(g), if (!conLado || g == 0.0) null else if (g > 0) "IZQUIERDA" else "DERECHA")
    }))

    @Test
    fun `una curva lleva su lado, su maxima y la velocidad de ese momento`() {
        val curva = curvas(0.0, 10.0, 22.0, 31.0, 12.0, 0.0).single()
        assertTrue(curva.izquierda)
        assertEquals(31.0, curva.grados, 0.0)
        assertEquals(63.0, curva.velocidad, 0.0)
        assertEquals(0.333, curva.km, 0.001)
        assertEquals(0.111, curva.desde, 0.001)
        assertEquals(0.444, curva.hasta, 0.001)
    }

    @Test
    fun `por debajo de 15 grados no es una curva`() = assertTrue(curvas(0.0, 14.9, -14.9, 0.0).isEmpty())

    @Test
    fun `si oscila alrededor de 15 grados sigue siendo una`() =
        assertEquals(1, curvas(0.0, 16.0, 13.0, 17.0, 12.0, 16.0, 0.0).size)

    @Test
    fun `al bajar de 8 grados se acaba`() = assertEquals(2, curvas(20.0, 7.9, 20.0).size)

    @Test
    fun `dos curvas enlazadas de lado contrario son dos`() =
        assertEquals(listOf(true, false), curvas(20.0, 30.0, -25.0, -20.0).map { it.izquierda })

    @Test
    fun `donde no hubo gps se corta`() = assertEquals(2, curvas(20.0, 22.0, sinGps, 21.0, 20.0).size)

    @Test
    fun `una ruta que no guarda el lado no tiene curvas`() = assertTrue(curvas(20.0, 40.0, conLado = false).isEmpty())

    @Test
    fun `la flecha va en su lado`() =
        assertEquals(listOf("← 20°", "31° →"), curvas(20.4, 0.0, -30.6).map { it.texto })
}

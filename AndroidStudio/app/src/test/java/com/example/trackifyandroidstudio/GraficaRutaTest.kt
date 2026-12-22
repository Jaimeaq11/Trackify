package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GraficaRutaTest {

    /** Puntos cada 111 m. */
    private fun punto(i: Int, inclinacion: Double = 5.0, lado: String? = "DERECHA", velocidad: Double = 60.0) =
        PuntoResponse(37 + i / 1000.0, -6.0, velocidad, inclinacion, lado)

    private val sinGps = PuntoResponse(0.0, 0.0, 60.0, 5.0, null)

    private fun linea(puntos: List<PuntoResponse>, columnas: Int) = recorridoDe(puntos).let { r ->
        lineaDe(r, 0.0, r.last().km, columnas) { it.punto.inclinacion }
    }

    @Test
    fun noSePierdeLaMayorInclinacionEnUnaRutaLarga() {
        for (pico in listOf(0, 3211, 4999)) {
            val l = linea(List(5000) { punto(it, if (it == pico) 48.0 else 5.0) }, 200)
            assertTrue(l.size <= 200)
            assertEquals(48.0, l.maxOf { it.punto.inclinacion }, 0.0)
        }
    }

    @Test
    fun alAmpliarSoloEntraLoQueSeVe() {
        val r = recorridoDe(List(1001) { punto(it, if (it == 900) 48.0 else 5.0) })
        val l = lineaDe(r, 0.0, r.last().km / 2, 40) { it.punto.inclinacion }
        assertEquals(5.0, l.maxOf { it.punto.inclinacion }, 0.0)
    }

    @Test
    fun dondeNoHuboGpsSeCorta() {
        val r = recorridoDe(listOf(punto(0), punto(1), sinGps, punto(2), punto(3)))
        assertEquals(listOf(false, false, true, false), r.map { it.corte })
        assertEquals(2, tramosDe(listOf(punto(0), punto(1), sinGps, punto(2), punto(3))).size)
    }

    @Test
    fun unSaltoImposibleSeCortaYNoSumaKilometros() {
        val puntos = listOf(punto(0), punto(1), punto(100), punto(101))
        val r = recorridoDe(puntos)
        assertTrue(r[2].corte)
        assertEquals(0.222, r.last().km, 0.001)
        assertEquals(2, tramosDe(puntos).size)
    }

    @Test
    fun elCorteNoSePierdeAlAgrupar() {
        val puntos = List(1000) { if (it == 500) sinGps else punto(it) }
        assertEquals(1, linea(puntos, 50).count { it.corte })
    }

    @Test
    fun paradoElBaileDelGpsNoSumaKilometros() {
        val r = recorridoDe(listOf(punto(0, velocidad = 1.0), punto(1, velocidad = 1.0), punto(2), punto(3)))
        assertEquals(0.222, r.last().km, 0.001)
        assertFalse(r.any { it.corte })
    }

    @Test
    fun sinMoverseNoHayGrafica() {
        assertTrue(recorridoDe(List(5) { punto(0) }).isEmpty())
        assertTrue(recorridoDe(listOf(sinGps, sinGps)).isEmpty())
    }
}

package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecorridoTest {

    /** Puntos cada 111 m. */
    private fun punto(i: Int, inclinacion: Double = 5.0, lado: String? = "DERECHA", velocidad: Double = 60.0) =
        PuntoResponse(37 + i / 1000.0, -6.0, velocidad, inclinacion, lado)

    private val sinGps = PuntoResponse(0.0, 0.0, 60.0, 5.0, null)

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
    fun paradoElBaileDelGpsNoSumaKilometros() {
        val r = recorridoDe(listOf(punto(0, velocidad = 1.0), punto(1, velocidad = 1.0), punto(2), punto(3)))
        assertEquals(0.222, r.last().km, 0.001)
        assertFalse(r.any { it.corte })
    }

    @Test
    fun sinMoverseNoHayRecorrido() {
        assertTrue(recorridoDe(List(5) { punto(0) }).isEmpty())
        assertTrue(recorridoDe(listOf(sinGps, sinGps)).isEmpty())
    }

    @Test
    fun encuentraDondeSeHizoCadaMaximo() {
        val r = recorridoDe(listOf(
            punto(0), punto(1, velocidad = 130.0), punto(2, 41.0, "DERECHA"), punto(3, 33.0, "IZQUIERDA"), punto(4, 50.0, null)
        ))
        assertEquals(1, puntoMaximo(r, Maximo.VELOCIDAD))
        assertEquals(2, puntoMaximo(r, Maximo.DERECHA))
        assertEquals(3, puntoMaximo(r, Maximo.IZQUIERDA))
    }

    @Test
    fun sinMedirNoHayPuntoMaximo() {
        val r = recorridoDe(List(4) { punto(it) })
        assertEquals(null, puntoMaximo(r, Maximo.IZQUIERDA))
        assertEquals(null, puntoMaximo(emptyList(), Maximo.VELOCIDAD))
    }
}

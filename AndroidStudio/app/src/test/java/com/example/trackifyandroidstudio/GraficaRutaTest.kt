package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GraficaRutaTest {

    private fun punto(i: Int, inclinacion: Double, lado: String?, velocidad: Double = 60.0) =
        PuntoResponse(37 + i / 1000.0, -6.0, velocidad, inclinacion, lado)

    private fun barras(puntos: List<PuntoResponse>, cuantas: Int) =
        recorridoDe(puntos).let { barrasDe(it, 0.0, it.last().km, cuantas) }

    @Test
    fun cadaTramoGuardaSuMaximoACadaLado() {
        val b = barras(
            listOf(
                punto(0, 10.0, "DERECHA"), punto(1, 20.0, "IZQUIERDA"), punto(2, 15.0, "DERECHA"),
                punto(8, 5.0, "IZQUIERDA", 90.0), punto(9, 7.0, "IZQUIERDA"), punto(10, 3.0, "IZQUIERDA")
            ), 2
        )
        assertEquals(15.0, b[0].derecha!!.punto.inclinacion, 0.0)
        assertEquals(20.0, b[0].izquierda!!.punto.inclinacion, 0.0)
        assertEquals(20.0, b[0].inclinacion.punto.inclinacion, 0.0)
        assertNull(b[1].derecha)
        assertEquals(7.0, b[1].izquierda!!.punto.inclinacion, 0.0)
        assertEquals(90.0, b[1].velocidad.punto.velocidad, 0.0)
    }

    @Test
    fun lasRutasAntiguasSinLadoVanHaciaArriba() {
        assertTrue(barras(List(100) { punto(it, 25.0, null) }, 40).all { it.izquierda == null && it.derecha != null })
    }

    @Test
    fun noSePierdeLaMayorInclinacionNiElUltimoPunto() {
        for (pico in listOf(0, 3211, 4999)) {
            val b = barras(List(5000) { punto(it, if (it == pico) 48.0 else 5.0, "DERECHA") }, 40)
            assertEquals(40, b.size)
            assertEquals(48.0, b.maxOf { it.inclinacion.punto.inclinacion }, 0.0)
        }
    }

    @Test
    fun alAmpliarSoloEntraLoQueSeVe() {
        val r = recorridoDe(List(1001) { punto(it, if (it == 900) 48.0 else 5.0, "DERECHA") })
        val b = barrasDe(r, 0.0, r.last().km / 2, 40)
        assertEquals(5.0, b.maxOf { it.inclinacion.punto.inclinacion }, 0.0)
    }

    @Test
    fun unTramoSinPuntosNoQuedaVacio() {
        val b = barras(listOf(punto(0, 5.0, "DERECHA"), punto(100, 30.0, "DERECHA")), 10)
        assertEquals(10, b.size)
        assertEquals(30.0, b[4].inclinacion.punto.inclinacion, 0.0)
    }

    @Test
    fun sinMoverseNoHayGrafica() {
        assertTrue(recorridoDe(List(5) { punto(0, 0.0, null) }).isEmpty())
        assertTrue(recorridoDe(emptyList()).isEmpty())
    }
}

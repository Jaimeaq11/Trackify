package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ImagenRutaTest {

    private fun p(lat: Double, lon: Double) = PuntoTrazada(lat, lon, 0.0)

    @Test
    fun `la inclinacion lleva los dos lados`() =
        assertEquals("← 38° · 42° →", inclinacionParaCompartir(38.4, 41.6))

    @Test
    fun `un lado sin medir no sale`() {
        assertEquals("← 38°", inclinacionParaCompartir(38.4, 0.0))
        assertEquals("42° →", inclinacionParaCompartir(0.0, 41.6))
    }

    @Test
    fun `sin inclinacion medida no hay dato`() = assertNull(inclinacionParaCompartir(0.0, 0.0))

    @Test
    fun `una ruta apaisada ocupa poco alto y una alargada no pasa del maximo`() {
        // En el ecuador un grado mide lo mismo en las dos direcciones
        assertEquals(100, altoTrazada(listOf(p(0.0, 0.0), p(0.5, 1.0)), ancho = 200, minimo = 50, maximo = 240))
        assertEquals(50, altoTrazada(listOf(p(0.0, 0.0), p(0.01, 1.0)), ancho = 200, minimo = 50, maximo = 240))
        assertEquals(240, altoTrazada(listOf(p(0.0, 0.0), p(1.0, 0.1)), ancho = 200, minimo = 50, maximo = 240))
    }

    @Test
    fun `una ruta sin moverse se queda en el minimo`() =
        assertEquals(50, altoTrazada(listOf(p(37.0, -6.0), p(37.0, -6.0)), ancho = 200, minimo = 50, maximo = 240))
}

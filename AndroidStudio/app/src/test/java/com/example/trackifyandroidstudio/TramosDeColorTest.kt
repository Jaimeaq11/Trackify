package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TramosDeColorTest {

    private fun ruta(vararg inclinaciones: Double) =
        inclinaciones.mapIndexed { i, grados -> PuntoResponse(37.0 + i * 0.001, -6.0, 60.0, grados, null) }

    @Test
    fun `los tramos seguidos del mismo color van juntos`() {
        val trozos = tramosDeColor(ruta(0.0, 5.0, 10.0))
        assertEquals(1, trozos.size)
        assertEquals(R.color.tumbada_baja, trozos[0].first)
        assertEquals(3, trozos[0].second.size)
    }

    @Test
    fun `entre dos puntos manda la mayor y no quedan huecos`() {
        val puntos = ruta(0.0, 5.0, 35.0, 5.0, 0.0)
        val trozos = tramosDeColor(puntos)
        assertEquals(listOf(R.color.tumbada_baja, R.color.tumbada_alta, R.color.tumbada_baja), trozos.map { it.first })
        assertEquals(listOf(puntos[1], puntos[2], puntos[3]), trozos[1].second)
        trozos.zipWithNext { a, b -> assertEquals(a.second.last(), b.second.first()) }
    }

    @Test
    fun `con un solo punto no hay linea`() = assertTrue(tramosDeColor(ruta(20.0)).isEmpty())
}

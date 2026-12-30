package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Test

class PuntosRutaTest {

    private val puntos = emptyList<PuntoResponse>()
    private var descargas = 0
    private var terminar: (List<PuntoResponse>?) -> Unit = {}
    private val recibido = mutableListOf<List<PuntoResponse>?>()

    private fun pedir(ruta: Long) = PuntosRuta.pedir(ruta, { recibido += it }) {
        descargas++
        terminar = it
    }

    @Test
    fun `dos pantallas que piden la misma ruta a la vez hacen una sola descarga`() {
        pedir(1)
        pedir(1)
        assertEquals(1, descargas)
        terminar(puntos)
        assertEquals(listOf(puntos, puntos), recibido)
    }

    @Test
    fun `la ultima ruta abierta no se vuelve a descargar`() {
        pedir(2)
        terminar(puntos)
        pedir(2)
        assertEquals(1, descargas)
        assertEquals(2, recibido.size)
    }

    @Test
    fun `si falla no se guarda y se puede reintentar`() {
        pedir(3)
        terminar(null)
        pedir(3)
        assertEquals(2, descargas)
        assertEquals(listOf<List<PuntoResponse>?>(null), recibido)
    }
}

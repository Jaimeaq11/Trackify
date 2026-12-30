package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Test

class TrazadaPublicaTest {

    private fun coordenadas(trazada: String?) = tramosPublicos(trazada).map { tramo -> tramo.map { it.latitud to it.longitud } }

    @Test
    fun soloDosSeparadoresCortanLaLinea() {
        assertEquals(
            listOf(listOf(37.1 to -6.5, 37.101 to -6.5), listOf(37.2 to -6.6, 37.201 to -6.6)),
            coordenadas("37.10000,-6.50000,0;37.10100,-6.50000,0;;37.20000,-6.60000,0;37.20100,-6.60000,0")
        )
    }

    /** La trazada pública va resumida: en una ruta larga sus puntos quedan lejos, y eso no es un hueco. */
    @Test
    fun dosPuntosADosKilometrosSiguenUnidos() {
        assertEquals(1, tramosPublicos("37.10000,-6.50000,0;37.11800,-6.50000,0").size)
    }

    @Test
    fun sinTrazadaNoHayTramos() {
        assertEquals(emptyList<List<PuntoResponse>>(), tramosPublicos(""))
        assertEquals(emptyList<List<PuntoResponse>>(), tramosPublicos(null))
        assertEquals(emptyList<List<PuntoResponse>>(), tramosPublicos("hola;;1"))
    }
}

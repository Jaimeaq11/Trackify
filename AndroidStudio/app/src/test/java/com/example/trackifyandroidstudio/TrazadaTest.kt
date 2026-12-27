package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TrazadaTest {

    @Test
    fun leeLosPuntosQueMandaElServidor() {
        assertEquals(
            listOf(PuntoTrazada(37.12345, -6.5, 12.0), PuntoTrazada(37.2, -6.6, 41.0)),
            leerTrazada("37.12345,-6.50000,12;37.20000,-6.60000,41")
        )
    }

    @Test
    fun dosSeparadoresSeguidosSonUnCorte() {
        assertEquals(
            listOf(false, true, false),
            leerTrazada("37.12,-6.50,12;;37.13,-6.50,41;37.14,-6.50,5").map { it.corte }
        )
    }

    @Test
    fun sinTrazadaOConTextoRaroNoFalla() {
        assertEquals(emptyList<PuntoTrazada>(), leerTrazada(null))
        assertEquals(emptyList<PuntoTrazada>(), leerTrazada(""))
        assertEquals(emptyList<PuntoTrazada>(), leerTrazada("hola;1,2"))
    }

    @Test
    fun fechaCercana() {
        val hoy = LocalDate.of(2026, 12, 20) // domingo
        assertEquals("Hoy, 9:05", Formato.fechaCercana("2026-12-20", "09:05:00", hoy))
        assertEquals("Ayer, 10:24", Formato.fechaCercana("2026-12-19", "10:24:00", hoy))
        assertEquals("Lunes", Formato.fechaCercana("2026-12-14", null, hoy))
        assertEquals("13 dic", Formato.fechaCercana("2026-12-13", "10:24:00", hoy))
        assertEquals("13 dic 2025", Formato.fechaCercana("2025-12-13", "10:24:00", hoy))
    }

    @Test
    fun duracionCorta() {
        assertEquals("45 s", Formato.duracionCorta(45))
        assertEquals("44 min", Formato.duracionCorta(44 * 60))
        assertEquals("1 h 05", Formato.duracionCorta(65 * 60))
    }
}

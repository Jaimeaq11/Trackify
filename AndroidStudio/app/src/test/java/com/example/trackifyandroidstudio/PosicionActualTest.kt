package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PosicionActualTest {

    @Test
    fun `con el dispositivo nunca se pide la ubicacion del movil`() {
        assertEquals(AvisoPosicion.DISPOSITIVO_SIN_CONECTAR, avisoDispositivo(conectado = false, conGps = false))
        assertEquals(AvisoPosicion.DISPOSITIVO_SIN_CONECTAR, avisoDispositivo(conectado = false, conGps = true))
        assertEquals(AvisoPosicion.DISPOSITIVO_SIN_GPS, avisoDispositivo(conectado = true, conGps = false))
        assertEquals(AvisoPosicion.NINGUNO, avisoDispositivo(conectado = true, conGps = true))
        for (c in listOf(true, false)) for (g in listOf(true, false)) assertFalse(avisoDispositivo(c, g).seActiva)
    }

    @Test
    fun `el gps vale siempre`() {
        assertTrue(valePosicion(esGps = true, msDesdeGps = null))
        assertTrue(valePosicion(esGps = true, msDesdeGps = 1_000L))
    }

    @Test
    fun `la red solo vale si no hay gps reciente`() {
        assertTrue(valePosicion(esGps = false, msDesdeGps = null))
        assertFalse(valePosicion(esGps = false, msDesdeGps = 2_000L))
        assertTrue(valePosicion(esGps = false, msDesdeGps = 20_000L))
    }
}

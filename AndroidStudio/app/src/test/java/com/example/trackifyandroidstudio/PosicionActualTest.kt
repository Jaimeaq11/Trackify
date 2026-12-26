package com.example.trackifyandroidstudio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PosicionActualTest {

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

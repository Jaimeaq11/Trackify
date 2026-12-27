package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AvisoSinGpsTest {

    private val INICIO = 1_000_000L
    private var ahora = INICIO
    private val aviso = AvisoSinGps()

    /** Un dato por segundo; devuelve cuántas veces ha cambiado el aviso. */
    private fun datos(segundos: Int, conGps: Boolean, parado: Boolean = false): Int = (1..segundos).count {
        ahora += 1_000
        aviso.dato(ahora, conGps, parado)
    }

    @Test
    fun unTunelNoAvisa() {
        datos(60, conGps = true)
        assertEquals(0, datos(150, conGps = false))
        assertEquals(0, datos(10, conGps = true))
    }

    @Test
    fun avisaUnaVezConLaHoraEnQueSePerdio() {
        datos(60, conGps = true)
        assertEquals(1, datos(600, conGps = false))
        assertEquals(INICIO + 61_000, aviso.desdeMs)
    }

    @Test
    fun seQuitaAlVolverLaSenalYPuedeVolverAAvisar() {
        datos(200, conGps = false)
        assertEquals(1, datos(5, conGps = true))
        assertNull(aviso.desdeMs)
        assertEquals(1, datos(200, conGps = false))
    }

    @Test
    fun empezarSinGpsTambienAvisa() {
        assertEquals(1, datos(200, conGps = false))
    }

    @Test
    fun siSePierdeYaParadoNoAvisa() {
        datos(60, conGps = true, parado = true)
        assertEquals(0, datos(3600, conGps = false, parado = true))
    }

    @Test
    fun entrarEnParadaPorFaltaDeGpsNoQuitaElAviso() {
        datos(200, conGps = false)
        assertEquals(0, datos(900, conGps = false, parado = true))
        assertTrue(aviso.desdeMs != null)
    }

    @Test
    fun elTextoDependeDeConQueSeGraba() {
        assertTrue(textoSinGps(Origen.DISPOSITIVO, ubicacionApagada = false).contains("dispositivo"))
        assertTrue(textoSinGps(Origen.MOVIL, ubicacionApagada = true).contains("Activa la ubicación"))
        assertFalse(textoSinGps(Origen.MOVIL, ubicacionApagada = false).contains("Activa"))
    }
}

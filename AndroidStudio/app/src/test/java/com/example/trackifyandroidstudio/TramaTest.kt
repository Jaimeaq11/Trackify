package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Lectura de las tramas que manda el ESP32 por Bluetooth. */
class TramaTest {

    private val delta = 1e-9

    @Test
    fun tramaCompletaDeCincoCampos() {
        val t = Telemetria.desdeTrama("37.2614,-6.9447,85.5,32.4,41.0")!!

        assertEquals(37.2614, t.latitud, delta)
        assertEquals(-6.9447, t.longitud, delta)
        assertEquals(85.5, t.velocidad, delta)
        assertEquals(32.4, t.inclinacion, delta)
        assertEquals(41.0, t.maxInclinacion2s, delta)
    }

    @Test
    fun tramaAntiguaDeCuatroCamposUsaLaInclinacionActualComoPico() {
        val t = Telemetria.desdeTrama("37.2614,-6.9447,85.5,32.4")!!

        assertEquals(32.4, t.maxInclinacion2s, delta)
    }

    @Test
    fun inclinacionALaIzquierdaConservaElSigno() {
        val t = Telemetria.desdeTrama("37.2614,-6.9447,60.0,-28.0,-35.5")!!

        assertEquals(-28.0, t.inclinacion, delta)
        assertEquals(-35.5, t.maxInclinacion2s, delta)
    }

    @Test
    fun sinSenialGpsLlegaACeroYSeAceptaIgual() {
        val t = Telemetria.desdeTrama("0.000000,0.000000,0.0,3.1,4.0\r\n")!!

        assertEquals(0.0, t.latitud, delta)
        assertEquals(0.0, t.longitud, delta)
        assertEquals(3.1, t.inclinacion, delta)
    }

    @Test
    fun camposIlegiblesQuedanACero() {
        val t = Telemetria.desdeTrama("abc,-6.9,xx,12.0,yy")!!

        assertEquals(0.0, t.latitud, delta)
        assertEquals(0.0, t.velocidad, delta)
        // Si el pico no se puede leer, se usa la inclinación actual
        assertEquals(12.0, t.maxInclinacion2s, delta)
    }

    @Test
    fun sinPosicionNoHayGps() {
        assertEquals(false, Telemetria.desdeTrama("0.0,0.0,0.0,1.0,1.0")!!.conGps)
        assertEquals(true, Telemetria.desdeTrama("37.26,-6.94,0.0,1.0,1.0")!!.conGps)
    }

    @Test
    fun tramaIncompletaSeDescarta() {
        assertNull(Telemetria.desdeTrama("37.26,-6.94,85.5"))
        assertNull(Telemetria.desdeTrama(""))
    }

    @Test
    fun laCalidadDelGpsLlegaHastaElPunto() {
        val t = Telemetria.desdeTrama("37.2614,-6.9447,85.5,32.4,41.0,9,1.25\r\n")!!
        assertEquals(9, t.satelites)
        assertEquals(1.25, t.hdop!!, 0.0)
        val punto = puntoDesde(t, 41.0, "")
        assertEquals(9, punto.satelites)
        assertEquals(1.25, punto.hdop!!, 0.0)
    }

    @Test
    fun sinCalidadDelGpsLosDemasDatosValenIgual() {
        // Firmware antiguo (5 campos) y módulo GPS callado (campos vacíos)
        for (trama in listOf("37.2614,-6.9447,85.5,32.4,41.0", "37.2614,-6.9447,85.5,32.4,41.0,,")) {
            val t = Telemetria.desdeTrama(trama)!!
            assertEquals(41.0, t.maxInclinacion2s, 0.0)
            assertNull(t.satelites)
            assertNull(t.hdop)
        }
    }
}

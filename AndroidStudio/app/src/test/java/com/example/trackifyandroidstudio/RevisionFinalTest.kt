package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Arreglos de la revisión final de la rama. */
class RevisionFinalTest {

    @Test
    fun elPuntoGuardaElPicoDesdeElPuntoAnterior() {
        // Pico justo antes de tomar el punto: no se pierde aunque el último dato sea pequeño
        val pico = PicoEntrePuntos()
        pico.registrar(Telemetria(0.0, 0.0, 50.0, inclinacion = 10.0, maxInclinacion2s = 12.0))
        pico.registrar(Telemetria(0.0, 0.0, 50.0, inclinacion = -41.0, maxInclinacion2s = -41.0))
        pico.registrar(Telemetria(0.0, 0.0, 50.0, inclinacion = 5.0, maxInclinacion2s = 5.0))
        assertEquals(-41.0, pico.tomar(), 0.0)
        // Tras tomarlo empieza de cero
        pico.registrar(Telemetria(0.0, 0.0, 50.0, inclinacion = 3.0, maxInclinacion2s = 3.0))
        assertEquals(3.0, pico.tomar(), 0.0)
    }

    @Test
    fun elPicoDeDosSegundosDelDispositivoNoVaALosPuntos() {
        // Con un punto por segundo saldría en varios seguidos; para la máxima de la ruta sí cuenta
        val pico = PicoEntrePuntos()
        pico.registrar(Telemetria(0.0, 0.0, 50.0, inclinacion = 20.0, maxInclinacion2s = 44.0))
        assertEquals(20.0, pico.tomar(), 0.0)
    }

    @Test
    fun puntoDesdeUsaElPicoQueSeLePasa() {
        val t = Telemetria(1.0, 2.0, 50.0, inclinacion = 5.0, maxInclinacion2s = 5.0)
        assertEquals(41.0, puntoDesde(t, -41.0, "10:00:00").inclinacion, 0.0)
    }

    @Test
    fun laRutaConservaSuDispositivoAunqueYaNoEsteConectado() {
        // Recuperada tras cerrar la app, sin reconectar: antes se quedaba sin serie y sin moto
        assertEquals("A1B2C3", serieDeLaRuta(Origen.DISPOSITIVO, guardada = "A1B2C3", conectada = null))
        // Manda el dispositivo con el que se empezó, no otro al que se conecte después
        assertEquals("A1B2C3", serieDeLaRuta(Origen.DISPOSITIVO, guardada = "A1B2C3", conectada = "FFFFFF"))
        assertEquals("FFFFFF", serieDeLaRuta(Origen.DISPOSITIVO, guardada = null, conectada = "FFFFFF"))
        assertEquals(null, serieDeLaRuta(Origen.MOVIL, guardada = null, conectada = "A1B2C3"))
    }

    @Test
    fun rutaDelMovilRelanzadaPorAndroidSeAvisaComoParada() {
        assertTrue(avisarParadaAlRelanzar(intentNulo = true, grabando = true, origen = Origen.MOVIL))
        assertFalse(avisarParadaAlRelanzar(intentNulo = false, grabando = true, origen = Origen.MOVIL))
        assertFalse(avisarParadaAlRelanzar(intentNulo = true, grabando = true, origen = Origen.DISPOSITIVO))
        assertFalse(avisarParadaAlRelanzar(intentNulo = true, grabando = false, origen = Origen.MOVIL))
    }
}

package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Test

/** Qué pasa al pulsar Iniciar y qué moto lleva la ruta al guardarla. */
class EleccionFuenteTest {

    @Test
    fun sinDispositivoYConMotoGrabaConElMovil() {
        assertEquals(AccionIniciar.GRABAR_MOVIL, EleccionFuente.alPulsarIniciar(false, false, 1))
    }

    @Test
    fun conDispositivoConectadoGrabaConElDispositivo() {
        assertEquals(AccionIniciar.GRABAR_DISPOSITIVO, EleccionFuente.alPulsarIniciar(true, true, 0))
    }

    @Test
    fun conDispositivoSinConectarPregunta() {
        assertEquals(AccionIniciar.PREGUNTAR_CONECTAR, EleccionFuente.alPulsarIniciar(true, false, 1))
    }

    @Test
    fun sinDispositivoYSinMotosPideMoto() {
        assertEquals(AccionIniciar.PEDIR_MOTO, EleccionFuente.alPulsarIniciar(false, false, 0))
    }

    @Test
    fun sinRedYSinCacheSeIniciaYSeResuelveAlGuardar() {
        assertEquals(AccionIniciar.GRABAR_MOVIL, EleccionFuente.alPulsarIniciar(false, false, null))
    }

    @Test
    fun conUnaMotoVaDirecta() {
        assertEquals(MotoAlGuardar.Directa(7), EleccionFuente.motoAlGuardar(listOf(7L), null))
    }

    @Test
    fun conVariasSeEligeLaUltimaUsadaConElMovil() {
        assertEquals(MotoAlGuardar.Elegir(7), EleccionFuente.motoAlGuardar(listOf(3L, 7L), 7L))
    }

    @Test
    fun conVariasSinUltimaValidaSeEligeLaPrimera() {
        assertEquals(MotoAlGuardar.Elegir(3), EleccionFuente.motoAlGuardar(listOf(3L, 7L), 9L))
        assertEquals(MotoAlGuardar.Elegir(3), EleccionFuente.motoAlGuardar(listOf(3L, 7L), null))
    }

    @Test
    fun sinMotosNoHayMoto() {
        assertEquals(MotoAlGuardar.Ninguna, EleccionFuente.motoAlGuardar(emptyList(), 7L))
    }
}

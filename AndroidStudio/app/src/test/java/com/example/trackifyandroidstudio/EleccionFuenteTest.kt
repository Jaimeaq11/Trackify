package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Test

/** Qué pasa al pulsar Iniciar y qué moto lleva la ruta al guardarla. */
class EleccionFuenteTest {

    @Test
    fun elSelectorRecuerdaLoUltimoElegido() {
        assertEquals(Origen.MOVIL, EleccionFuente.elegida(Origen.MOVIL, tieneDispositivos = true))
        assertEquals(Origen.DISPOSITIVO, EleccionFuente.elegida(Origen.DISPOSITIVO, tieneDispositivos = true))
        // Recién vinculado, sin haber elegido nunca
        assertEquals(Origen.DISPOSITIVO, EleccionFuente.elegida(null, tieneDispositivos = true))
    }

    @Test
    fun sinDispositivoVinculadoSoloQuedaElMovil() {
        assertEquals(Origen.MOVIL, EleccionFuente.elegida(null, tieneDispositivos = false))
        assertEquals(Origen.MOVIL, EleccionFuente.elegida(Origen.DISPOSITIVO, tieneDispositivos = false))
    }

    @Test
    fun sinDispositivoSePuedeMirarEsaOpcion() {
        assertEquals(Origen.DISPOSITIVO, EleccionFuente.elegida(Origen.MOVIL, tieneDispositivos = false, mirandoDispositivo = true))
    }

    @Test
    fun conElMovilElegidoGrabaConElMovilAunqueElDispositivoEsteConectado() {
        assertEquals(AccionIniciar.GRABAR_MOVIL, EleccionFuente.alPulsarIniciar(Origen.MOVIL, true))
    }

    @Test
    fun sinDispositivoGrabaConElMovilSinPedirNada() {
        assertEquals(AccionIniciar.GRABAR_MOVIL, EleccionFuente.alPulsarIniciar(Origen.MOVIL, false))
    }

    @Test
    fun conDispositivoConectadoGrabaConElDispositivo() {
        assertEquals(AccionIniciar.GRABAR_DISPOSITIVO, EleccionFuente.alPulsarIniciar(Origen.DISPOSITIVO, true))
    }

    @Test
    fun conDispositivoSinConectarPrimeroSeConecta() {
        assertEquals(AccionIniciar.CONECTAR, EleccionFuente.alPulsarIniciar(Origen.DISPOSITIVO, false))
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

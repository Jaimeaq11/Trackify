package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cuándo es parada, cuándo se sigue y cuánto tiempo se descuenta. */
class DetectorParadasTest {

    private val INICIO = 1_000_000L
    private var ahora = INICIO
    private val detector = DetectorParadas()

    private fun empezar(origen: Origen = Origen.MOVIL) = detector.iniciar(ahora, origen)

    /** Un dato por segundo durante [segundos]. */
    private fun rodar(segundos: Int, kmh: Double, conGps: Boolean = true) = repeat(segundos) {
        ahora += 1_000
        detector.dato(ahora, kmh, conGps)
    }

    /** Sin datos: solo la comprobación periódica. */
    private fun sinDatos(segundos: Int) = repeat(segundos) {
        ahora += 1_000
        detector.revisar(ahora)
    }

    private fun paradoSegundos() = detector.paradoMs(ahora) / 1000

    @Test
    fun unSemaforoNoEsParada() {
        empezar()
        rodar(60, 50.0)
        rodar(110, 0.0)
        rodar(10, 40.0)
        assertFalse(detector.parado)
        assertEquals(0, paradoSegundos())
    }

    @Test
    fun dosSemaforosSeguidosNoSeSuman() {
        empezar()
        rodar(110, 0.0)
        rodar(10, 40.0)
        rodar(110, 0.0)
        assertFalse(detector.parado)
    }

    @Test
    fun tras2MinEsParadaYSeDescuentaDesdeQueEmpezo() {
        empezar()
        rodar(60, 50.0)
        rodar(120, 3.0)
        assertFalse(detector.parado)
        rodar(1, 3.0)
        assertTrue(detector.parado)
        assertEquals(120, paradoSegundos())
        rodar(600, 0.0)
        assertEquals(720, paradoSegundos())
    }

    @Test
    fun alArrancarSigueYElTiempoParadoSeQueda() {
        empezar()
        rodar(60, 50.0)
        rodar(301, 0.0)
        rodar(1, 30.0)
        assertTrue(detector.parado)
        rodar(2, 30.0)
        assertFalse(detector.parado)
        assertEquals(301, paradoSegundos())
        rodar(60, 30.0)
        assertEquals(301, paradoSegundos())
    }

    @Test
    fun unSaltoSueltoDelGpsNoReanudaNiRetrasaLaParada() {
        empezar()
        rodar(60, 50.0)
        rodar(60, 0.0)
        rodar(1, 25.0)
        rodar(60, 0.0)
        assertTrue(detector.parado)
        rodar(1, 25.0)
        rodar(10, 0.0)
        rodar(1, 25.0)
        assertTrue(detector.parado)
    }

    @Test
    fun dosDatosRapidosConUnHuecoEnMedioNoSonPonerseEnMarcha() {
        empezar()
        rodar(130, 0.0)
        rodar(1, 25.0)
        sinDatos(30)
        rodar(1, 25.0)
        assertTrue(detector.parado)
    }

    @Test
    fun dispositivoSinCorrienteEsParadaDesdeElUltimoDato() {
        empezar(Origen.DISPOSITIVO)
        rodar(60, 50.0)
        sinDatos(119)
        assertFalse(detector.parado)
        sinDatos(1)
        assertTrue(detector.parado)
        assertEquals(120, paradoSegundos())
    }

    @Test
    fun frenarYQuitarElContactoCuentaDesdeQueSeFreno() {
        empezar(Origen.DISPOSITIVO)
        rodar(60, 50.0)
        rodar(31, 0.0)
        sinDatos(90)
        assertTrue(detector.parado)
        assertEquals(120, paradoSegundos())
    }

    @Test
    fun siElMovilSeDuermeSeDescuentaIgual() {
        empezar(Origen.DISPOSITIVO)
        rodar(60, 50.0)
        // La comprobación periódica llega una hora tarde
        ahora += 3_600_000
        assertTrue(detector.revisar(ahora))
        assertEquals(3600, paradoSegundos())
    }

    @Test
    fun unTunelNoEsParadaPeroUnGarajeSi() {
        empezar()
        rodar(60, 80.0)
        rodar(599, 0.0, conGps = false)
        assertFalse(detector.parado)
        rodar(1, 0.0, conGps = false)
        assertTrue(detector.parado)
        assertEquals(600, paradoSegundos())
    }

    @Test
    fun frenarJustoDespuesDelTunelEmpiezaACeroLos2Min() {
        empezar()
        rodar(60, 80.0)
        rodar(240, 0.0, conGps = false)
        rodar(60, 0.0)
        assertFalse(detector.parado)
    }

    @Test
    fun elRatoDelDialogoDeGuardarNoCuentaComoParada() {
        empezar()
        rodar(301, 0.0)
        assertEquals(300, paradoSegundos())
        detector.pausar(ahora)
        ahora += 600_000
        detector.reanudar(ahora)
        assertTrue(detector.parado)
        assertEquals(300, paradoSegundos())
        rodar(10, 0.0)
        assertEquals(310, paradoSegundos())
    }

    @Test
    fun seguirGrabandoEnMarchaNoHeredaElTiempoLento() {
        empezar()
        rodar(100, 0.0)
        detector.pausar(ahora)
        ahora += 600_000
        detector.reanudar(ahora)
        rodar(60, 0.0)
        assertFalse(detector.parado)
        assertEquals(0, paradoSegundos())
    }

    @Test
    fun laRutaSeRecuperaEnPlenaParada() {
        empezar()
        rodar(301, 0.0)
        val guardado = detector.estado()
        ahora += 3_600_000

        val otro = DetectorParadas()
        otro.restaurar(guardado, ahora, Origen.MOVIL)
        assertTrue(otro.parado)
        assertEquals(3900, otro.paradoMs(ahora) / 1000)
    }

    @Test
    fun soloAvisaCuandoCambia() {
        empezar()
        var avisos = 0
        repeat(300) { ahora += 1_000; if (detector.dato(ahora, 0.0, true)) avisos++ }
        assertEquals(1, avisos)
        repeat(60) { ahora += 1_000; if (detector.dato(ahora, 50.0, true)) avisos++ }
        assertEquals(2, avisos)
    }
}

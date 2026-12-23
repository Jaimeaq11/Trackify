package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Test

class BusquedaUbicacionTest {

    private class Fuente(
        override val origen: Origen,
        override val lista: Boolean = false,
        override val conGps: Boolean = false,
        override val apagada: Boolean = false
    ) : FuenteTelemetria {
        override val textoEstado = ""
        override val esError = false
        override val tipoServicio = 0
        override fun añadirObservador(observador: ObservadorFuente) {}
        override fun quitarObservador(observador: ObservadorFuente) {}
        override fun empezar() {}
        override fun parar() {}
    }

    @Test fun movilSinSenalBusca() =
        assertEquals(PasoUbicacion.BUSCANDO, pasoUbicacion(Fuente(Origen.MOVIL)))

    @Test fun movilConSenalEmpieza() =
        assertEquals(PasoUbicacion.ENCONTRADA, pasoUbicacion(Fuente(Origen.MOVIL, lista = true, conGps = true)))

    @Test fun movilConLaUbicacionApagada() =
        assertEquals(PasoUbicacion.UBICACION_APAGADA, pasoUbicacion(Fuente(Origen.MOVIL, apagada = true)))

    @Test fun dispositivoConectadoSinSenalBusca() =
        assertEquals(PasoUbicacion.BUSCANDO, pasoUbicacion(Fuente(Origen.DISPOSITIVO, lista = true)))

    @Test fun dispositivoConSenalEmpieza() =
        assertEquals(PasoUbicacion.ENCONTRADA, pasoUbicacion(Fuente(Origen.DISPOSITIVO, lista = true, conGps = true)))

    @Test fun dispositivoSinConexion() =
        assertEquals(PasoUbicacion.SIN_CONEXION, pasoUbicacion(Fuente(Origen.DISPOSITIVO)))

    @Test fun dispositivoConElBluetoothApagado() =
        assertEquals(PasoUbicacion.SIN_CONEXION, pasoUbicacion(Fuente(Origen.DISPOSITIVO, apagada = true)))
}

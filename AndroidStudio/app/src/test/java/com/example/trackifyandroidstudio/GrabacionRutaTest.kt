package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cálculo de la distancia de la ruta (fórmula de Haversine) con sus filtros. */
class GrabacionRutaTest {

    private fun punto(lat: Double, lon: Double, velocidad: Double = 60.0) =
        PuntoRequest(latitud = lat, longitud = lon, velocidad = velocidad, inclinacion = 0.0, hora = "")

    private fun distancia(vararg puntos: PuntoRequest) = GrabacionRuta.calcularDistanciaKm(puntos.toList())

    @Test
    fun unGradoDeLatitudSonUnos111Km() {
        // 2πR/360 con R = 6371 km → 111,19 km
        assertEquals(111.19, distancia(punto(37.0, -6.9), punto(38.0, -6.9)), 0.001)
    }

    @Test
    fun distanciaRealHuelvaSevilla() {
        // Huelva (37.2614, -6.9447) → Sevilla (37.3891, -5.9845): unos 86 km en línea recta
        val km = distancia(punto(37.2614, -6.9447), punto(37.3891, -5.9845))
        assertEquals(85.8, km, 1.0)
    }

    @Test
    fun seSumanTodosLosTramos() {
        val km = distancia(punto(37.0, -6.9), punto(37.5, -6.9), punto(38.0, -6.9))
        assertEquals(111.19, km, 0.01)
    }

    @Test
    fun sinPuntosOConUnoLaDistanciaEsCero() {
        assertEquals(0.0, distancia(), 0.0)
        assertEquals(0.0, distancia(punto(37.0, -6.9)), 0.0)
    }

    @Test
    fun losPuntosSinSenialGpsNoCuentan() {
        // Un (0,0) en medio sumaría miles de km falsos (viaje al golfo de Guinea)
        val km = distancia(punto(37.0, -6.9), punto(0.0, 0.0), punto(37.0, -6.9))
        assertEquals(0.0, km, 0.0)
    }

    @Test
    fun paradoElBaileDelGpsNoSumaDistancia() {
        // Dos puntos a ~50 m pero los dos a menos de 3 km/h (semáforo, gasolinera…)
        val km = distancia(punto(37.2614, -6.9447, velocidad = 1.0), punto(37.2618, -6.9447, velocidad = 2.0))
        assertEquals(0.0, km, 0.0)
    }

    @Test
    fun alArrancarDesdeParadoSiCuenta() {
        // Basta con que uno de los dos puntos vaya en marcha
        val km = distancia(punto(37.0, -6.9, velocidad = 0.0), punto(38.0, -6.9, velocidad = 50.0))
        assertEquals(111.19, km, 0.001)
    }

    // ---------- Fuente y puntos ----------

    @Test
    fun puntoGuardaElPicoSinSignoYSuLado() {
        val p = puntoDesde(Telemetria(37.0, -6.9, 60.0, -30.0, -41.0), -41.0, "2026-12-16T10:00:00")

        assertEquals(41.0, p.inclinacion, 1e-9)
        assertEquals(60.0, p.velocidad, 1e-9)
        assertEquals("IZQUIERDA", p.lado)
        assertEquals("DERECHA", puntoDesde(Telemetria(37.0, -6.9, 60.0, 5.0, 5.0), 5.0, "").lado)
        assertEquals(null, puntoDesde(Telemetria(37.0, -6.9, 0.0, 0.0, 0.0), 0.0, "").lado)
    }

    @Test
    fun origenSeLeeDelTextoGuardado() {
        assertEquals(Origen.MOVIL, origenDesdeTexto("MOVIL"))
        assertEquals(Origen.DISPOSITIVO, origenDesdeTexto("DISPOSITIVO"))
        assertNull(origenDesdeTexto(null))
        assertNull(origenDesdeTexto("otro"))
    }

    @Test
    fun soloSeReconectaElDispositivoEnRutasDelDispositivo() {
        assertTrue(mantenerConexionPara(true, Origen.DISPOSITIVO))
        assertFalse(mantenerConexionPara(true, Origen.MOVIL))
        assertFalse(mantenerConexionPara(false, Origen.DISPOSITIVO))
    }
}

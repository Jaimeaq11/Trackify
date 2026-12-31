package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CasaProbableTest {

    private fun ruta(trazada: String?) = RutaResponse(
        id = 1, nombre = "Ruta", descripcion = null, fecha = "2026-12-30", horaInicio = null, horaFin = null, distanciaKm = 10.0,
        duracionSegundos = 600, velocidadMaxima = 80.0, inclinacionMaxima = 20.0, trazada = trazada
    )

    private fun desde(latitud: Double, longitud: Double) = ruta("$latitud,$longitud,0;37.90000,-6.90000,12")

    @Test
    fun sinRutasNoPropone() = assertNull(casaProbable(emptyList()))

    @Test
    fun siCadaVezSaleDeUnSitioNoPropone() =
        assertNull(casaProbable(listOf(desde(37.1, -6.5), desde(37.2, -6.6), desde(37.3, -6.7))))

    @Test
    fun entreDosCasasGanaLaMasRepetida() {
        // Unos 100 m entre salidas de la misma casa: nunca se aparca justo en el mismo punto
        val casa = casaProbable(
            listOf(desde(37.2, -6.6), desde(37.1, -6.5), desde(37.1009, -6.5), desde(37.2009, -6.6), desde(37.1, -6.501))
        )!!
        assertEquals(37.1003, casa.first, 0.0005)
        assertEquals(-6.5003, casa.second, 0.0005)
    }

    @Test
    fun lasRutasSinGpsNoCuentan() =
        assertNull(casaProbable(listOf(ruta(null), ruta(""), ruta("0.0,0.0,0"), ruta("0.0,0.0,0"), desde(37.1, -6.5))))
}

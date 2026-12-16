package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Formatos que se ven en las pantallas de la app. */
class FormatoTest {

    @Test
    fun duracionConYSinHoras() {
        assertEquals("00:00", Formato.duracion(0L))
        assertEquals("12:34", Formato.duracion(754L))
        assertEquals("1:24:05", Formato.duracion(5045L))
    }

    @Test
    fun numerosConComaDecimalYUnidades() {
        assertEquals("32,5 km", Formato.distancia(32.456))
        assertEquals("112 km/h", Formato.velocidad(112.3))
        assertEquals("42,5°", Formato.inclinacion(42.47))
    }

    @Test
    fun fechaDeLaApi() {
        // El mes abreviado depende de los datos de idioma del sistema ("dic" o "dic."),
        // así que se comprueba el principio
        assertTrue(Formato.fecha("2026-12-06").startsWith("6 dic"))
        // Si no se puede leer, se devuelve tal cual en vez de fallar
        assertEquals("ayer", Formato.fecha("ayer"))
    }

    @Test
    fun horaSinSegundos() {
        assertEquals("10:15", Formato.hora("10:15:30"))
    }

    @Test
    fun ladosMuestraIzquierdaYDerecha() {
        assertEquals("Izq. 41,0° · Der. 35,5°", Formato.lados(41.0, 35.5))
    }
}

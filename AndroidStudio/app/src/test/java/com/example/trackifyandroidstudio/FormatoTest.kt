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
        assertEquals("1.240,5 km", Formato.distancia(1240.5))
        assertEquals("112 km/h", Formato.velocidad(112.3))
        assertEquals("42,5°", Formato.inclinacion(42.47))
        assertEquals("42,5°", Formato.maxima(42.47))
        assertEquals("—", Formato.maxima(0.0)) // no se midió: un 0,0° parecería un dato
    }

    @Test
    fun gradosEnDirectoSinParpadeo() {
        // Cerca del que se ve no cambia (23,5° no salta entre 23 y 24)
        assertEquals(23, Formato.gradosEnDirecto(23.5, 23))
        assertEquals(23, Formato.gradosEnDirecto(22.4, 23))
        // Al alejarse lo suficiente, redondea
        assertEquals(24, Formato.gradosEnDirecto(23.8, 23))
        assertEquals(22, Formato.gradosEnDirecto(22.2, 23))
        assertEquals(41, Formato.gradosEnDirecto(40.9, 23))
        // Con signo: izquierda negativa
        assertEquals(-12, Formato.gradosEnDirecto(-12.3, 0))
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
    fun elTotalSoloSaleSiHuboParadas() {
        assertEquals("3 h 10", Formato.totalConParadas(3600, 11400))
        assertEquals(null, Formato.totalConParadas(3600, 3600))
        assertEquals(null, Formato.totalConParadas(3600, 3630))
        assertEquals(null, Formato.totalConParadas(3600, null))
    }

    @Test
    fun gradosConSuLado() {
        assertEquals("32° izquierda", Formato.gradosConLado(32.4, "IZQUIERDA"))
        assertEquals("8° derecha", Formato.gradosConLado(8.0, "DERECHA"))
        assertEquals("0°", Formato.gradosConLado(0.3, "DERECHA"))
        assertEquals("12°", Formato.gradosConLado(12.0, null))
    }

    @Test
    fun horaSinSegundos() {
        assertEquals("10:15", Formato.hora("10:15:30"))
    }

    @Test
    fun nombreDelMes() {
        assertEquals("Enero", Formato.mes(1))
        assertEquals("Diciembre", Formato.mes(12))
    }
}

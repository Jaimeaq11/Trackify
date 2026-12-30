package com.example.trackifyandroidstudio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RutaCortaTest {
    @Test
    fun soloSePreguntaConPocosSegundos() {
        assertTrue(esRutaCorta(0))
        assertTrue(esRutaCorta(29))
        assertFalse(esRutaCorta(30))
    }
}

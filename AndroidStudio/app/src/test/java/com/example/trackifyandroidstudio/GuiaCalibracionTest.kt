package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuiaCalibracionTest {

    @Test
    fun `empieza y acaba recta para que el bucle no de saltos`() {
        assertEquals(0f, GuiaCalibracionView.anguloEn(0f), 0.01f)
        assertEquals(0f, GuiaCalibracionView.anguloEn(1f), 0.01f)
    }

    @Test
    fun `se queda quieta dentro de lo que vale para calibrar`() {
        val quieta = GuiaCalibracionView.anguloEn(0.6f)
        assertTrue(quieta > GuiaCalibracionView.ANGULO_MINIMO && quieta < GuiaCalibracionView.ANGULO_MAXIMO)
        assertEquals(quieta, GuiaCalibracionView.anguloEn(0.5f), 0.01f)
    }

    @Test
    fun `siempre se inclina a la derecha y sin saltos`() {
        val angulos = (0..400).map { GuiaCalibracionView.anguloEn(it / 400f) }
        assertTrue(angulos.all { it in 0f..GuiaCalibracionView.ANGULO_GUIA })
        assertTrue(angulos.zipWithNext().all { (a, b) -> kotlin.math.abs(a - b) < 1f })
    }
}

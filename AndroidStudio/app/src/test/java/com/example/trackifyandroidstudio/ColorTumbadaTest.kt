package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Test

/** Color de la tumbada: verde → amarillo → naranja → rojo, igual a los dos lados. */
class ColorTumbadaTest {

    private fun canal(color: Int, desplazamiento: Int) = (color shr desplazamiento) and 0xFF

    @Test
    fun coloresDeLosTramos() {
        assertEquals(0xFF4ADE80.toInt(), ColorTumbada.argb(0.0))
        assertEquals(0xFFFACC15.toInt(), ColorTumbada.argb(22.0))
        assertEquals(0xFFFB923C.toInt(), ColorTumbada.argb(-38.0))
        assertEquals(0xFFF87171.toInt(), ColorTumbada.argb(70.0))
    }

    @Test
    fun entreDosTramosMezclaPocoAPoco() {
        val color = ColorTumbada.argb(11.0)
        // A medias entre #4ADE80 y #FACC15
        assertEquals((0x4A + 0xFA) / 2.0, canal(color, 16).toDouble(), 1.0)
        assertEquals((0xDE + 0xCC) / 2.0, canal(color, 8).toDouble(), 1.0)
        assertEquals((0x80 + 0x15) / 2.0, canal(color, 0).toDouble(), 1.0)
        assertEquals(0xFF, canal(color, 24))
    }

    @Test
    fun valorRaroNoRompe() {
        assertEquals(0xFF4ADE80.toInt(), ColorTumbada.argb(Double.NaN))
    }

    @Test
    fun enClaroUsaTonosMasOscuros() {
        assertEquals(0xFF15803D.toInt(), ColorTumbada.argb(0.0, oscuro = false))
        assertEquals(0xFFB7791F.toInt(), ColorTumbada.argb(22.0, oscuro = false))
        assertEquals(0xFFEA580C.toInt(), ColorTumbada.argb(-38.0, oscuro = false))
        assertEquals(0xFFDC2626.toInt(), ColorTumbada.argb(70.0, oscuro = false))
    }
}

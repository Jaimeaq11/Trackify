package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Test

/** Mayor tumbada a cada lado durante una ruta (izquierda negativa, derecha positiva). */
class MaximosLadoTest {

    private val delta = 1e-9

    @Test
    fun cadaLadoGuardaSuMaximo() {
        val m = MaximosLado()
        m.registrar(-41.0)
        m.registrar(35.0)
        m.registrar(-28.0)

        assertEquals(41.0, m.izquierda, delta)
        assertEquals(35.0, m.derecha, delta)
    }

    @Test
    fun sinCurvasAUnLadoEsCero() {
        val m = MaximosLado()
        m.registrar(20.0)

        assertEquals(0.0, m.izquierda, delta)
        assertEquals(20.0, m.derecha, delta)
    }

    @Test
    fun reiniciarVuelveACero() {
        val m = MaximosLado()
        m.registrar(-30.0)
        m.reiniciar()

        assertEquals(0.0, m.izquierda, delta)
    }
}

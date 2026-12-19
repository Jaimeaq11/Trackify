package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Test

class EncuadreFotoTest {

    private val margen = 0.01f
    private fun apaisada() = EncuadreFoto(400, 200).apply { diametro = 100f }

    private fun comprobar(e: EncuadreFoto, izquierda: Float, arriba: Float, lado: Float) {
        assertEquals(izquierda, e.izquierda, margen)
        assertEquals(arriba, e.arriba, margen)
        assertEquals(lado, e.lado, margen)
    }

    @Test
    fun `al abrir se ve el centro y el lado corto llena el circulo`() {
        val e = apaisada()
        assertEquals(0.5f, e.escala, margen)
        comprobar(e, 100f, 0f, 200f)
    }

    @Test
    fun `al arrastrar a la derecha se ve lo que habia a la izquierda`() {
        comprobar(apaisada().apply { mover(20f, 0f) }, 60f, 0f, 200f)
    }

    @Test
    fun `no deja huecos por mucho que se arrastre`() {
        comprobar(apaisada().apply { mover(999f, 999f) }, 0f, 0f, 200f)
        comprobar(apaisada().apply { mover(-999f, -999f) }, 200f, 0f, 200f)
    }

    @Test
    fun `el zoom deja quieto el punto que se toca y tiene limites`() {
        val e = apaisada()
        e.ampliar(2f, 25f, 0f) // se toca el píxel 250 de la foto
        assertEquals(250f, e.centroX + 25f / e.escala, margen)
        assertEquals(100f, e.lado, margen)
        e.ampliar(50f, 0f, 0f)
        assertEquals(EncuadreFoto.ZOOM_MAXIMO, e.zoom, margen)
        e.ampliar(0.1f, 0f, 0f)
        assertEquals(200f, e.lado, margen)
    }

    @Test
    fun `al quitar el zoom en una esquina la foto vuelve a llenar el circulo`() {
        val e = apaisada().apply { ampliar(4f, 0f, 0f); mover(999f, 999f) }
        comprobar(e, 0f, 0f, 50f)
        e.ampliar(1f, 0f, 0f)
        comprobar(e, 0f, 0f, 200f)
    }

    @Test
    fun `girar mantiene el mismo punto en el centro y cuatro giros lo dejan igual`() {
        val e = apaisada().apply { mover(50f, 0f) } // lo de la izquierda pasa a estar arriba
        e.girar()
        assertEquals(200, e.ancho)
        comprobar(e, 0f, 0f, 200f)
        repeat(3) { e.girar() }
        assertEquals(400, e.ancho)
        comprobar(e, 0f, 0f, 200f)
    }
}

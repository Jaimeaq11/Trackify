package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class FichaMapaTest {

    private val zona = Caja(0f, 0f, 1000f, 1000f)

    /** La ficha mide 100 x 40 y el punto elegido está en ([x], [y]). */
    private fun sitio(
        x: Float, y: Float, puntos: List<Pair<Float, Float>>,
        cortes: List<Boolean> = puntos.map { false }, ocupado: List<Caja> = emptyList(), actual: SitioFicha? = null
    ) = sitioParaFicha(x, y, 100f, 40f, listOf(20f, 60f, 120f), 5f, zona, ocupado, puntos, cortes, actual)

    private fun pisa(sitio: SitioFicha?, x: Float, y: Float, puntos: List<Pair<Float, Float>>): Boolean {
        val s = sitio!!
        return (0..1000).any { paso ->
            puntos.zipWithNext().any { (a, b) ->
                val px = a.first + (b.first - a.first) * paso / 1000
                val py = a.second + (b.second - a.second) * paso / 1000
                px in x + s.dx..x + s.dx + 100 && py in y + s.dy..y + s.dy + 40
            }
        }
    }

    @Test
    fun sinNadaEnMedioVaALaDerecha() {
        val vertical = listOf(500f to 0f, 500f to 1000f)
        assertEquals(SitioFicha(LadoFicha.DERECHA, 20f, -20f), sitio(500f, 500f, vertical))
    }

    @Test
    fun noSePoneEncimaDeLaRuta() {
        val horizontal = listOf(0f to 500f, 1000f to 500f)
        val cruce = listOf(0f to 500f, 1000f to 500f, 500f to 0f, 500f to 1000f)
        val ida = listOf(450f to 0f, 500f to 500f, 560f to 520f, 530f to 1000f)
        listOf(horizontal, cruce, ida).forEach { assertFalse(pisa(sitio(500f, 500f, it), 500f, 500f, it)) }
        assertEquals(LadoFicha.ABAJO, sitio(500f, 500f, horizontal)?.lado)
    }

    @Test
    fun siNoHayHuecoTapaLoMenosPosible() {
        // Rayas cada 30: siempre pisa alguna. A la izquierda del punto no hay tantas
        val rayas = (0..33).flatMap { i -> listOf((if (i % 2 == 0) 495f else 0f) to i * 30f, 1000f to i * 30f) }
        val cortes = rayas.indices.map { it % 2 == 0 }
        assertEquals(LadoFicha.IZQUIERDA, sitio(500f, 480f, rayas, cortes)?.lado)
    }

    @Test
    fun noSeSaleDeLaPantallaNiTapaLosBotones() {
        val vertical = listOf(950f to 0f, 950f to 1000f)
        assertEquals(LadoFicha.IZQUIERDA, sitio(950f, 500f, vertical)?.lado)
        val boton = Caja(800f, 400f, 940f, 600f)
        val s = sitio(950f, 500f, vertical, ocupado = listOf(boton))!!
        assertFalse(boton.toca(Caja(950 + s.dx, 500 + s.dy, 1050 + s.dx, 540 + s.dy)))
        assertEquals(null, sitioParaFicha(500f, 500f, 2000f, 40f, listOf(20f), 5f, zona, emptyList(), vertical, listOf(false, false)))
    }

    @Test
    fun siDondeEstaSigueValiendoNoSeMueve() {
        val vertical = listOf(500f to 0f, 500f to 1000f)
        val izquierda = SitioFicha(LadoFicha.IZQUIERDA, -120f, -20f)
        assertEquals(izquierda, sitio(500f, 500f, vertical, actual = izquierda))
        assertEquals(LadoFicha.DERECHA, sitio(500f, 500f, vertical + (430f to 1000f) + (430f to 0f), actual = izquierda)?.lado)
    }

    private val linea = listOf(0f to 0f, 100f to 0f, 200f to 0f, 200f to 300f)
    private val cortes = listOf(false, false, false, true)

    @Test
    fun seCogeElPuntoMasCercanoAunqueSeToqueEntreDos() {
        assertEquals(1, puntoTocado(linea, cortes, 100f, 10f, 30f))
        assertEquals(1, puntoTocado(linea, cortes, 140f, 5f, 30f))
        assertEquals(2, puntoTocado(linea, cortes, 160f, 5f, 30f))
        assertEquals(0, puntoTocado(linea, cortes, 0f, 0f, 30f))
    }

    @Test
    fun lejosDeLaRutaOEnUnCorteNoHayNada() {
        assertEquals(null, puntoTocado(linea, cortes, 100f, 200f, 30f))
        assertEquals(null, puntoTocado(linea, cortes, 200f, 150f, 30f))
        assertEquals(3, puntoTocado(linea, cortes, 200f, 290f, 30f))
        assertEquals(null, puntoTocado(emptyList(), emptyList(), 0f, 0f, 30f))
    }
}

package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FiltroRutasTest {

    // Como llegan del servidor: la más reciente primero
    private val rutas = listOf(
        ruta(1, "Sierra de Cádiz", "2026-12-19", km = 50.0, tumbada = 30.0, segundos = 4000, moto = 7L to "La Roja"),
        ruta(2, "Curvas de Aracena", "2026-12-01", km = 120.0, tumbada = 45.0, segundos = 3000, moto = 7L to "La Roja", origen = Origen.MOVIL),
        ruta(3, "Vuelta corta", "2026-11-30", km = 10.0, tumbada = 12.0, segundos = 900, moto = 3L to "Ábaco"),
        ruta(4, "Playa", "2025-12-31", km = 80.0, tumbada = 20.0, segundos = 9000)
    )

    private fun ids(filtro: FiltroRutas) = filtro.aplicar(rutas).map { it.id }

    @Test
    fun sinFiltrosSalenTodasEnElMismoOrden() {
        assertEquals(listOf(1L, 2L, 3L, 4L), ids(FiltroRutas()))
        assertFalse(FiltroRutas().filtra)
        assertFalse(FiltroRutas(orden = OrdenRutas.LARGAS).filtra)
        assertFalse(FiltroRutas(texto = "  ").filtra)
    }

    @Test
    fun buscaSinImportarTildesMayusculasNiEspaciosAlrededor() {
        assertEquals(listOf(1L), ids(FiltroRutas(texto = " CADIZ ")))
        assertEquals(listOf(2L), ids(FiltroRutas(texto = "áracena")))
        assertEquals(emptyList<Long>(), ids(FiltroRutas(texto = "Ronda")))
    }

    @Test
    fun lasFechasIncluyenLosDosExtremos() {
        assertEquals(listOf(1L, 2L), ids(FiltroRutas(desde = "2026-12-01", hasta = "2026-12-19")))
        assertEquals(listOf(2L, 3L), ids(FiltroRutas(desde = "2026-11-30", hasta = "2026-12-18")))
        assertEquals(listOf(4L), ids(FiltroRutas(hasta = "2025-12-31")))
    }

    @Test
    fun motoYOrigen() {
        assertEquals(listOf(1L, 2L), ids(FiltroRutas(motoId = 7)))
        assertEquals(listOf(2L), ids(FiltroRutas(origen = Origen.MOVIL)))
        assertEquals(listOf(1L), ids(FiltroRutas(motoId = 7, origen = Origen.DISPOSITIVO)))
        assertTrue(FiltroRutas(motoId = 7).filtra)
    }

    @Test
    fun orden() {
        assertEquals(listOf(2L, 4L, 1L, 3L), ids(FiltroRutas(orden = OrdenRutas.LARGAS)))
        assertEquals(listOf(2L, 1L, 4L, 3L), ids(FiltroRutas(orden = OrdenRutas.TUMBADA)))
        assertEquals(listOf(4L, 1L, 2L, 3L), ids(FiltroRutas(orden = OrdenRutas.TIEMPO)))
        assertEquals(listOf(2L, 1L), ids(FiltroRutas(motoId = 7, orden = OrdenRutas.LARGAS)))
    }

    @Test
    fun motosDeLasRutasSinRepetirYPorNombre() {
        assertEquals(listOf(3L to "Ábaco", 7L to "La Roja"), FiltroRutas.motos(rutas))
    }
}

fun ruta(
    id: Long, nombre: String = "Ruta $id", fecha: String = "2026-12-19", km: Double = 0.0, tumbada: Double = 0.0,
    segundos: Long = 0, moto: Pair<Long, String>? = null, origen: Origen = Origen.DISPOSITIVO,
    izquierda: Double = 0.0, derecha: Double = 0.0, velocidad: Double = 0.0,
    segundosTotales: Long? = null
) = RutaResponse(
    id = id, nombre = nombre, descripcion = null, fecha = fecha, horaInicio = null, horaFin = null,
    distanciaKm = km, duracionSegundos = segundos, velocidadMaxima = velocidad, inclinacionMaxima = tumbada,
    motoId = moto?.first, motoNombre = moto?.second, origen = origen.name,
    inclinacionMaxIzquierda = izquierda, inclinacionMaxDerecha = derecha,
    duracionTotalSegundos = segundosTotales
)

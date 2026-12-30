package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class EstadisticasRutasTest {

    private val rutas = listOf(
        ruta(1, fecha = "2026-12-19", km = 50.0, segundos = 3600, izquierda = 41.5, velocidad = 90.0),
        ruta(2, fecha = "2026-12-01", km = 100.0, segundos = 3000, izquierda = 41.5, velocidad = 112.0),
        ruta(3, fecha = "2026-03-10", km = 30.0, segundos = 600, izquierda = 10.0, velocidad = 80.0),
        ruta(4, fecha = "2025-12-31", km = 20.0, segundos = 7200, derecha = 38.0, velocidad = 60.0)
    )

    private fun en(periodo: Periodo) = EstadisticasRutas(rutas.filter { periodo.contiene(it.fecha) })

    @Test
    fun totalesYRecordsDeTodo() {
        val e = en(Periodo())

        assertEquals(4, e.rutas)
        assertEquals(200.0, e.distanciaKm, 0.001)
        assertEquals(14400L, e.segundos)
        assertEquals(50.0, e.mediaKm, 0.001)
        assertEquals(1L, e.izquierda?.id) // empata con la 2: gana la más reciente
        assertEquals(4L, e.derecha?.id)
        assertEquals(2L, e.velocidad?.id)
        assertEquals(2L, e.masLarga?.id)
        assertEquals(4L, e.masTiempo?.id)
    }

    @Test
    fun porAnioYPorMes() {
        assertEquals(3, en(Periodo(2026)).rutas)
        assertEquals(1L, en(Periodo(2026)).masTiempo?.id)
        assertEquals(2, en(Periodo(2026, 12)).rutas) // diciembre de 2025 no cuenta
        assertEquals(0, en(Periodo(2024)).rutas)
    }

    @Test
    fun elTotalSumaLasParadasYLasRutasAntiguasCuentanLoQueRodaron() {
        val e = EstadisticasRutas(listOf(
            ruta(1, segundos = 3600, segundosTotales = 7200),
            ruta(2, segundos = 600)
        ))

        assertEquals(4200L, e.segundos)
    }

    @Test
    fun sinCurvasAUnLadoNoHayRecord() {
        assertNull(en(Periodo(2026)).derecha)
    }

    @Test
    fun sinRutasTodoACeroYSinRecords() {
        val e = EstadisticasRutas(emptyList())

        assertEquals(0.0, e.mediaKm, 0.0)
        assertNull(e.masLarga)
        assertNull(e.izquierda)
    }

    @Test
    fun barrasDelUltimoAnioDelAnioYDelMes() {
        val hoy = LocalDate.of(2026, 12, 19)
        val todo = barrasKm(rutas, Periodo(), hoy)
        // Desde la primera ruta de los 12 últimos meses, no desde enero vacío; diciembre de 2025 ya no entra
        assertEquals(12, todo.size)
        assertEquals("Enero 2026", todo.first().nombre)
        assertEquals("Dic", todo.last().etiqueta)
        assertEquals(en(Periodo(2026, 12)).distanciaKm, todo.last().km, 0.001)

        // Empieza en el primer mes con rutas
        val desdeMarzo = barrasKm(rutas.filter { it.fecha.startsWith("2026") }, Periodo(), hoy)
        assertEquals("Marzo 2026", desdeMarzo.first().nombre)
        assertEquals(10, desdeMarzo.size)

        // Con rutas en un solo mes, sus días
        val unMes = barrasKm(rutas, Periodo(2025), hoy)
        assertEquals(31, unMes.size)
        assertEquals(en(Periodo(2025)).distanciaKm, unMes.sumOf { it.km }, 0.001)

        val dias = barrasKm(rutas, Periodo(2026, 12), hoy)
        assertEquals(31, dias.size)
        assertEquals(en(Periodo(2026, 12)).distanciaKm, dias.sumOf { it.km }, 0.001)
    }

    @Test
    fun soloSeOfrecenLosAniosYMesesConRutas() {
        assertEquals(listOf(2026, 2025), Periodo.anios(rutas))
        assertEquals(listOf(3, 12), Periodo.meses(rutas, 2026))
        assertEquals(listOf(12), Periodo.meses(rutas, 2025))
    }

    @Test
    fun elEjeDeLaGraficaVaEnNumerosRedondos() {
        assertEquals(25.0, pasoEje(75.0), 0.0)
        assertEquals(50.0, pasoEje(76.0), 0.0)
        assertEquals(1.0, pasoEje(0.0), 0.0)
        assertEquals(200.0, pasoEje(412.0), 0.0)
    }
}


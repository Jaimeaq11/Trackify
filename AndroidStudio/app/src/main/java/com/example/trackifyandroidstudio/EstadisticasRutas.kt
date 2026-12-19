package com.example.trackifyandroidstudio

import java.io.Serializable
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.ceil
import kotlin.math.log10
import kotlin.math.pow

/** Todo, un año o un mes de un año. */
data class Periodo(val anio: Int? = null, val mes: Int? = null) : Serializable {

    fun contiene(fecha: String): Boolean = when {
        anio == null -> true
        mes == null -> anioDe(fecha) == anio
        else -> anioDe(fecha) == anio && mesDe(fecha) == mes
    }

    companion object {
        // Las fechas vienen como "2026-12-19"
        private fun anioDe(fecha: String) = fecha.take(4).toIntOrNull()
        private fun mesDe(fecha: String) = fecha.drop(5).take(2).toIntOrNull()

        /** Años con rutas, el más reciente primero. */
        fun anios(rutas: List<RutaResponse>): List<Int> =
            rutas.mapNotNull { anioDe(it.fecha) }.distinct().sortedDescending()

        /** Meses de ese año con rutas (1 = enero), en orden. */
        fun meses(rutas: List<RutaResponse>, anio: Int): List<Int> =
            rutas.filter { anioDe(it.fecha) == anio }.mapNotNull { mesDe(it.fecha) }.distinct().sorted()
    }
}

/** Una barra de la gráfica: lo que pone debajo, su nombre completo y los km. */
data class BarraKm(val etiqueta: String, val nombre: String, val km: Double)

/** Km de cada mes (de ese año, o de los últimos 12 si es todo) o de cada día si hay un mes elegido. */
fun barrasKm(rutas: List<RutaResponse>, periodo: Periodo, hoy: LocalDate = LocalDate.now()): List<BarraKm> {
    fun km(inicioFecha: String) = rutas.filter { it.fecha.startsWith(inicioFecha) }.sumOf { it.distanciaKm }
    if (periodo.anio != null && periodo.mes != null) {
        val mes = YearMonth.of(periodo.anio, periodo.mes)
        return (1..mes.lengthOfMonth()).map { dia ->
            val fecha = mes.atDay(dia).toString()
            BarraKm(if (dia == 1 || dia % 5 == 0) "$dia" else "", Formato.fecha(fecha), km(fecha))
        }
    }
    val ultimo = periodo.anio?.let { YearMonth.of(it, 12) } ?: YearMonth.from(hoy)
    return (11L downTo 0L).map { ultimo.minusMonths(it) }.map { mes ->
        val nombre = Formato.mes(mes.monthValue)
        BarraKm(nombre.take(1), "$nombre ${mes.year}", km(mes.toString()))
    }
}

/** Tope redondo del eje: 1, 2, 4, 5, 8 o 10 por la potencia de 10 que toque (640 → 800, 180 → 200). */
fun topeEje(maximo: Double): Double {
    if (maximo <= 0) return 1.0
    val base = 10.0.pow(ceil(log10(maximo)) - 1)
    return listOf(1, 2, 4, 5, 8, 10).map { it * base }.first { it >= maximo * 0.9999 }
}

/** Totales y récords de un grupo de rutas. Cada récord es la ruta donde se hizo, o null si nadie pasa de 0. */
class EstadisticasRutas(rutas: List<RutaResponse>) {
    val rutas = rutas.size
    val distanciaKm = rutas.sumOf { it.distanciaKm }
    val segundos = rutas.sumOf { it.duracionSegundos }
    val mediaKm = if (rutas.isEmpty()) 0.0 else distanciaKm / rutas.size

    val izquierda = rutas.record { it.inclinacionMaxIzquierda }
    val derecha = rutas.record { it.inclinacionMaxDerecha }
    val velocidad = rutas.record { it.velocidadMaxima }
    val masLarga = rutas.record { it.distanciaKm }
    val masTiempo = rutas.record { it.duracionSegundos.toDouble() }

    /** Si empatan se queda la primera, que es la más reciente. */
    private fun List<RutaResponse>.record(valor: (RutaResponse) -> Double): RutaResponse? =
        maxByOrNull(valor)?.takeIf { valor(it) > 0 }
}

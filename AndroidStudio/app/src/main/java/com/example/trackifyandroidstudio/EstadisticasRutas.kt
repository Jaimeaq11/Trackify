package com.example.trackifyandroidstudio

import java.io.Serializable
import java.time.LocalDate
import java.time.YearMonth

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

/**
 * Km de cada mes desde el primero con rutas (los 12 últimos como mucho, o los de ese año), o de cada día si hay un mes
 * elegido o solo hay rutas en uno: una sola barra no diría nada.
 */
fun barrasKm(rutas: List<RutaResponse>, periodo: Periodo, hoy: LocalDate = LocalDate.now()): List<BarraKm> {
    fun km(inicioFecha: String) = rutas.filter { it.fecha.startsWith(inicioFecha) }.sumOf { it.distanciaKm }
    val meses = rutas.filter { periodo.contiene(it.fecha) }
        .mapNotNull { runCatching { YearMonth.parse(it.fecha.take(7)) }.getOrNull() }.distinct().sorted()
    val soloUno = if (periodo.anio != null && periodo.mes != null) YearMonth.of(periodo.anio, periodo.mes) else meses.singleOrNull()
    if (soloUno != null) {
        return (1..soloUno.lengthOfMonth()).map { dia ->
            val fecha = soloUno.atDay(dia).toString()
            BarraKm(if (dia == 1 || dia % 5 == 0) "$dia" else "", Formato.fecha(fecha), km(fecha))
        }
    }
    val actual = YearMonth.from(hoy)
    // Un año que aún no ha acabado llega hasta el mes en que estamos
    val ultimo = periodo.anio?.let { minOf(YearMonth.of(it, 12), actual) } ?: actual
    val primero = maxOf(ultimo.minusMonths(11), meses.firstOrNull() ?: ultimo)
    return generateSequence(primero) { it.plusMonths(1) }.takeWhile { it <= ultimo }.map { mes ->
        val nombre = Formato.mes(mes.monthValue)
        BarraKm(nombre.take(3), "$nombre ${mes.year}", km(mes.toString()))
    }.toList()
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

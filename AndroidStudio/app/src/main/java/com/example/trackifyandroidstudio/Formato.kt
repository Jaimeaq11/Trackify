package com.example.trackifyandroidstudio

import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Formato único para mostrar datos al usuario en toda la app
 * (unidades siempre visibles y mismo estilo en todas las pantallas).
 */
object Formato {

    private val localeEs = Locale("es", "ES")
    private val formatoFechaApi = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val formatoFechaVisible = SimpleDateFormat("d MMM yyyy", localeEs)

    /** 754 s → "12:34"; 5045 s → "1:24:05" */
    fun duracion(segundos: Long): String {
        val h = segundos / 3600
        val m = (segundos % 3600) / 60
        val s = segundos % 60
        return if (h > 0) {
            String.format(localeEs, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(localeEs, "%02d:%02d", m, s)
        }
    }

    /** 11400 s → "3 h 10 min"; 1500 s → "25 min" */
    fun tiempoTotal(segundos: Long): String {
        val h = segundos / 3600
        val m = (segundos % 3600) / 60
        return if (h > 0) "$h h $m min" else "$m min"
    }

    /** "Total 3 h 10 min", o null si no hubo paradas (o la ruta es de antes de detectarlas). */
    fun totalConParadas(enMarcha: Long, total: Long?): String? =
        if (total == null || total <= enMarcha) null else "Total ${tiempoTotal(total)}"

    /** 32.456 → "32,5 km"; 1240.5 → "1.240,5 km" */
    fun distancia(km: Double): String = String.format(localeEs, "%,.1f km", km)

    /** 112.3 → "112 km/h" */
    fun velocidad(kmh: Double): String = String.format(localeEs, "%.0f km/h", kmh)

    /** Número sin decimales si es entero ("120"), con uno si no ("98,5"). */
    fun numero(valor: Double): String =
        if (valor % 1.0 == 0.0) String.format(localeEs, "%.0f", valor) else String.format(localeEs, "%.1f", valor)

    /** 42.47 → "42,5°" */
    fun inclinacion(grados: Double): String = String.format(localeEs, "%.1f°", grados)

    /**
     * Grados enteros (con signo) para el número en directo, con histéresis: no cambia hasta que
     * el valor se aleja 0,75° del que se ve, así no parpadea entre 23° y 24° si está en 23,5°.
     */
    fun gradosEnDirecto(grados: Double, anterior: Int): Int =
        if (abs(grados - anterior) < 0.75) anterior else grados.roundToInt()

    /** 12 → "Diciembre" */
    fun mes(mes: Int): String = DateFormatSymbols(localeEs).months[mes - 1].replaceFirstChar { it.titlecase(localeEs) }

    /** "2026-12-06" → "6 dic 2026" (si no se puede leer, se devuelve tal cual) */
    fun fecha(fechaApi: String): String = try {
        formatoFechaApi.parse(fechaApi)?.let { formatoFechaVisible.format(it) } ?: fechaApi
    } catch (_: Exception) {
        fechaApi
    }

    /** "10:15:30" → "10:15" */
    fun hora(horaApi: String): String = horaApi.take(5)
}

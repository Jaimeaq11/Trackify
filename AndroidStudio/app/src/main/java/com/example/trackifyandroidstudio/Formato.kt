package com.example.trackifyandroidstudio

import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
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

    /** Como [tiempoTotal], pero una ruta de menos de un minuto sale en segundos. */
    fun enMarcha(segundos: Long): String = if (segundos < 60) "$segundos s" else tiempoTotal(segundos)

    /** Para la lista, donde cabe poco: "1 h 32", "44 min" */
    fun duracionCorta(segundos: Long): String =
        if (segundos < 3600) enMarcha(segundos) else String.format(localeEs, "%d h %02d", segundos / 3600, segundos % 3600 / 60)

    /** El tiempo con las paradas ("3 h 10"), o null si no las hubo (o la ruta es de antes de detectarlas). */
    fun totalConParadas(enMarcha: Long, total: Long?): String? =
        total?.takeIf { it / 60 > enMarcha / 60 }?.let(::duracionCorta)

    /** 32.456 → "32,5 km"; 1240.5 → "1.240,5 km" */
    fun distancia(km: Double): String = String.format(localeEs, "%,.1f km", km)

    /** Lo que se oculta alrededor de un sitio: 500 → "500 m", 1500 → "1,5 km" */
    fun alrededor(metros: Int): String = if (metros < 1000) "$metros m" else "${numero(metros / 1000.0)} km"

    /** Punto de la ruta: 4.83 → "4,8", siempre con un decimal */
    fun kilometro(km: Double): String = String.format(localeEs, "%.1f", km)

    /** 112.3 → "112 km/h" */
    fun velocidad(kmh: Double): String = String.format(localeEs, "%.0f km/h", kmh)

    /** 112.3 → "112", para cuando la unidad va aparte */
    fun velocidadSinUnidad(kmh: Double): String = String.format(localeEs, "%.0f", kmh)

    /** Número sin decimales si es entero ("120"), con uno si no ("98,5"). */
    fun numero(valor: Double): String =
        if (valor % 1.0 == 0.0) String.format(localeEs, "%.0f", valor) else String.format(localeEs, "%.1f", valor)

    /** 42.47 → "42,5°" */
    fun inclinacion(grados: Double): String = String.format(localeEs, "%.1f°", grados)

    /** Máxima de una ruta o moto: un 0 exacto es que no se midió (sin giróscopo, o sin llegar a 10 km/h). */
    fun maxima(grados: Double): String = if (grados > 0) inclinacion(grados) else "—"

    /** 42.47 → "42°", para leerlo de un vistazo */
    fun gradosEnteros(grados: Double): String = "${grados.roundToInt()}°"

    /** "32° izquierda"; sin el lado si va recto o si la ruta es de antes de guardarlo */
    fun gradosConLado(grados: Double, lado: String?): String = gradosEnteros(grados) + when {
        lado == null || grados.roundToInt() == 0 -> ""
        lado == "IZQUIERDA" -> " izquierda"
        else -> " derecha"
    }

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

    /** "Hoy, 10:24", "Domingo, 9:10", "12 dic" o, de otro año, "12 dic 2025" */
    fun fechaCercana(fechaApi: String, horaApi: String?, hoy: LocalDate = LocalDate.now()): String {
        val dia = runCatching { LocalDate.parse(fechaApi) }.getOrNull() ?: return fechaApi
        val cerca = when (ChronoUnit.DAYS.between(dia, hoy)) {
            0L -> "Hoy"
            1L -> "Ayer"
            in 2L..6L -> dia.dayOfWeek.getDisplayName(TextStyle.FULL, localeEs).replaceFirstChar { it.titlecase(localeEs) }
            else -> return if (dia.year == hoy.year) fecha(fechaApi).removeSuffix(" ${dia.year}") else fecha(fechaApi)
        }
        return if (horaApi.isNullOrBlank()) cerca else "$cerca, ${hora(horaApi).removePrefix("0")}"
    }

    /** "1.240" */
    fun miles(numero: Long): String = String.format(localeEs, "%,d", numero)

    /** "10:15:30" → "10:15" */
    fun hora(horaApi: String): String = horaApi.take(5)
}

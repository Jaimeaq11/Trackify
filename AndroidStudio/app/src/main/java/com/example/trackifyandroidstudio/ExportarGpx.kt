package com.example.trackifyandroidstudio

import java.text.Normalizer
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * La ruta en GPX, el formato que entienden las demás apps de mapas. La velocidad va donde la ponen los Garmin; la
 * inclinación no tiene sitio en el formato, así que va aparte y los programas que no la conocen se la saltan.
 */
fun gpxDe(nombre: String, fecha: String, puntos: List<PuntoResponse>, zona: ZoneId = ZoneId.systemDefault()): String =
    buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<gpx version=\"1.1\" creator=\"Trackify\" xmlns=\"http://www.topografix.com/GPX/1/1\"")
        append(" xmlns:gpxtpx=\"http://www.garmin.com/xmlschemas/TrackPointExtension/v2\"")
        append(" xmlns:trackify=\"https://trackify-sc4j.onrender.com/gpx\">\n")
        append("<trk><name>${paraXml(nombre)}</name>\n")
        tramosDe(conInstante(fecha, puntos, zona)).forEach { tramo ->
            append("<trkseg>\n")
            tramo.forEach { p ->
                append(String.format(Locale.US, "<trkpt lat=\"%.6f\" lon=\"%.6f\">", p.latitud, p.longitud))
                p.hora?.let { append("<time>$it</time>") }
                append("<extensions><gpxtpx:TrackPointExtension>")
                append(String.format(Locale.US, "<gpxtpx:speed>%.1f</gpxtpx:speed>", p.velocidad / 3.6))
                append("</gpxtpx:TrackPointExtension>")
                append(String.format(Locale.US, "<trackify:inclinacion>%.1f</trackify:inclinacion>", p.inclinacion))
                p.lado?.let { append("<trackify:lado>${paraXml(it)}</trackify:lado>") }
                append("</extensions></trkpt>\n")
            }
            append("</trkseg>\n")
        }
        append("</trk>\n</gpx>\n")
    }

/** Cambia la hora de cada punto por el momento exacto en UTC. Una hora que salta atrás es que ha pasado la medianoche. */
private fun conInstante(fecha: String, puntos: List<PuntoResponse>, zona: ZoneId): List<PuntoResponse> {
    var dia = runCatching { LocalDate.parse(fecha) }.getOrNull()
    var anterior: LocalTime? = null
    return puntos.map { p ->
        val hora = runCatching { LocalTime.parse(p.hora) }.getOrNull()
        val a = anterior
        // Más de 12 h: así el cambio al horario de invierno, que repite una hora, no cuenta como otro día
        if (hora != null && a != null && Duration.between(hora, a).toHours() >= 12) dia = dia?.plusDays(1)
        if (hora != null) anterior = hora
        val momento = if (hora == null) null else dia?.atTime(hora)?.atZone(zona)?.toInstant()?.truncatedTo(ChronoUnit.SECONDS)
        p.copy(hora = momento?.toString())
    }
}

/** Los símbolos que rompen un XML, escapados, y sin los caracteres de control que no admite. */
private fun paraXml(texto: String): String =
    texto.filter { it >= ' ' }.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

/** "¡Subida a Berrocal!" → "subida-a-berrocal-2026-12-21" */
fun nombreArchivo(nombre: String, fecha: String): String {
    val limpio = Normalizer.normalize(nombre, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "")
        .lowercase(Locale.ROOT)
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .take(60)
        .trim('-')
    return "${limpio.ifEmpty { "ruta" }}-$fecha"
}

/** Los puntos de la ruta para dibujarla en una [TrazadaView], con sus cortes. */
fun trazadaDe(puntos: List<PuntoResponse>): List<PuntoTrazada> =
    tramosDe(puntos).flatMapIndexed { t, tramo ->
        tramo.mapIndexed { i, p -> PuntoTrazada(p.latitud, p.longitud, p.inclinacion, corte = t > 0 && i == 0) }
    }

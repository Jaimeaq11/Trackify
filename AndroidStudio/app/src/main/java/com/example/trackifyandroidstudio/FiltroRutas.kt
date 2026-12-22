package com.example.trackifyandroidstudio

import java.io.Serializable
import java.text.Normalizer

enum class OrdenRutas(val texto: String) {
    RECIENTES("Más recientes"),
    LARGAS("Más largas"),
    TUMBADA("Más inclinación"),
    TIEMPO("Más tiempo en marcha")
}

/**
 * Lo que se ha elegido en Rutas para encontrar una ruta. Se aplica en el móvil, sobre la lista
 * que ya se ha bajado. Las fechas van como en la API ("2026-12-19"), que se comparan como texto.
 */
data class FiltroRutas(
    val texto: String = "",
    val motoId: Long? = null,
    val desde: String? = null,
    val hasta: String? = null,
    val origen: Origen? = null,
    val orden: OrdenRutas = OrdenRutas.RECIENTES
) : Serializable {

    /** true si puede dejar rutas fuera (el orden no quita ninguna). */
    val filtra: Boolean
        get() = texto.isNotBlank() || motoId != null || desde != null || hasta != null || origen != null

    /** Cuántos hay puestos en la hoja de filtros, contando el orden. */
    val puestos: Int
        get() = listOf(motoId != null, desde != null || hasta != null, origen != null, orden != OrdenRutas.RECIENTES)
            .count { it }

    fun aplicar(rutas: List<RutaResponse>): List<RutaResponse> {
        val buscado = sinTildes(texto.trim())
        val quedan = rutas.filter { ruta ->
            (buscado.isEmpty() || buscado in sinTildes(ruta.nombre)) &&
                (motoId == null || ruta.motoId == motoId) &&
                (desde == null || ruta.fecha >= desde) &&
                (hasta == null || ruta.fecha <= hasta) &&
                (origen == null || ruta.origen == origen.name)
        }
        return when (orden) {
            OrdenRutas.RECIENTES -> quedan // ya vienen así del servidor
            OrdenRutas.LARGAS -> quedan.sortedByDescending { it.distanciaKm }
            OrdenRutas.TUMBADA -> quedan.sortedByDescending { it.inclinacionMaxima }
            OrdenRutas.TIEMPO -> quedan.sortedByDescending { it.duracionSegundos }
        }
    }

    companion object {
        /** Motos que salen en las rutas (id y nombre), por orden alfabético. */
        fun motos(rutas: List<RutaResponse>): List<Pair<Long, String>> =
            rutas.mapNotNull { r -> r.motoId?.let { it to r.motoNombre.orEmpty() } }
                .distinctBy { it.first }
                .sortedBy { sinTildes(it.second) }

        /** "Cádiz" y "cadiz" cuentan como lo mismo. */
        private fun sinTildes(texto: String): String =
            Normalizer.normalize(texto.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    }
}

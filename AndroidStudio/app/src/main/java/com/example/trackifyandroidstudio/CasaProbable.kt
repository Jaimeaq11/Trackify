package com.example.trackifyandroidstudio

private const val MISMO_SITIO_KM = 0.3

/**
 * El sitio desde el que más sale, para proponerlo al marcar la casa; null si no se repite ninguno. Se calcula en el móvil y no
 * se manda a ningún sitio: es solo una propuesta.
 */
fun casaProbable(rutas: List<RutaResponse>): Pair<Double, Double>? {
    val salidas = rutas.mapNotNull { leerTrazada(it.trazada).firstOrNull() }.filter { hayGps(it.latitud, it.longitud) }
    val casa = salidas
        .map { a -> salidas.filter { b -> kmEntre(a.latitud, a.longitud, b.latitud, b.longitud) < MISMO_SITIO_KM } }
        .maxByOrNull { it.size }
        ?.takeIf { it.size >= 2 } ?: return null
    return casa.map { it.latitud }.average() to casa.map { it.longitud }.average()
}

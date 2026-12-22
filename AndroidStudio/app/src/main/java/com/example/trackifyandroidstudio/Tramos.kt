package com.example.trackifyandroidstudio

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Entre dos puntos seguidos (cada 2 s; en una parada, cada minuto) no se puede avanzar tanto: es un hueco
 * sin datos o un salto del GPS. Ahí la trazada se corta y no se suman kilómetros.
 */
const val SALTO_KM = 0.5

/** El ESP32 manda 0,0 mientras no tiene GPS. */
fun hayGps(latitud: Double, longitud: Double) = abs(latitud) > 0.0001 || abs(longitud) > 0.0001

/** Distancia entre dos coordenadas (Haversine). */
fun kmEntre(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
    return 6371.0 * 2 * asin(sqrt(a))
}

/** Los puntos con GPS, partidos donde faltó o donde hay un salto imposible. */
fun tramosDe(puntos: List<PuntoResponse>): List<List<PuntoResponse>> {
    val tramos = mutableListOf<MutableList<PuntoResponse>>()
    var anterior: PuntoResponse? = null
    for (p in puntos) {
        if (!hayGps(p.latitud, p.longitud)) {
            anterior = null
            continue
        }
        val a = anterior
        if (a == null || kmEntre(a.latitud, a.longitud, p.latitud, p.longitud) > SALTO_KM) tramos += mutableListOf<PuntoResponse>()
        tramos.last() += p
        anterior = p
    }
    return tramos
}

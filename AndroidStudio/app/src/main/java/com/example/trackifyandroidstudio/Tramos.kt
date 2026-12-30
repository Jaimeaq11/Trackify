package com.example.trackifyandroidstudio

import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Entre dos puntos seguidos (cada segundo; en una parada, cada minuto) no se puede avanzar tanto: es un hueco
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

/** Un punto de la ruta y a qué distancia de la salida está. Con [corte], no se une con el anterior. */
class PuntoKm(val km: Double, val punto: PuntoResponse, val corte: Boolean = false)

/** Los puntos con su distancia, que no suma parado ni en los cortes; vacío si la ruta no se mueve del sitio. */
fun recorridoDe(puntos: List<PuntoResponse>): List<PuntoKm> {
    var km = 0.0
    val recorrido = mutableListOf<PuntoKm>()
    tramosDe(puntos).forEach { tramo ->
        tramo.forEachIndexed { i, b ->
            if (i > 0) {
                val a = tramo[i - 1]
                val parado = a.velocidad < GrabacionRuta.VELOCIDAD_MIN_KMH && b.velocidad < GrabacionRuta.VELOCIDAD_MIN_KMH
                if (!parado) km += kmEntre(a.latitud, a.longitud, b.latitud, b.longitud)
            }
            recorrido += PuntoKm(km, b, corte = i == 0 && recorrido.isNotEmpty())
        }
    }
    return if (km > 0) recorrido else emptyList()
}

/** Los récords que se hicieron en un punto concreto de la ruta. */
enum class Maximo { VELOCIDAD, IZQUIERDA, DERECHA }

/** Posición en [recorrido] del punto donde se hizo ese máximo; null si no se midió (sin puntos, o sin el lado guardado). */
fun puntoMaximo(recorrido: List<PuntoKm>, maximo: Maximo): Int? {
    val valor: (PuntoResponse) -> Double = when (maximo) {
        Maximo.VELOCIDAD -> { p -> p.velocidad }
        else -> { p -> if (p.lado == maximo.name) p.inclinacion else 0.0 }
    }
    return recorrido.indices.maxByOrNull { valor(recorrido[it].punto) }?.takeIf { valor(recorrido[it].punto) > 0 }
}

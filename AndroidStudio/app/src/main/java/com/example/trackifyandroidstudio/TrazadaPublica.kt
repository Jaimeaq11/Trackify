package com.example.trackifyandroidstudio

/**
 * El recorrido de una ruta publicada ("lat,lon,0;lat,lon,0;;lat,lon,0") en tramos. El 0 va donde las rutas propias llevan la
 * inclinación. Aquí solo cortan los ";;": va resumido, así que dos puntos lejos no son un hueco del GPS (ver tramosDe).
 */
fun tramosPublicos(trazada: String?): List<List<PuntoResponse>> = trazada.orEmpty().split(";;").map { tramo ->
    tramo.split(';').mapNotNull { punto ->
        val partes = punto.split(',').mapNotNull { it.toDoubleOrNull() }
        if (partes.size >= 2) PuntoResponse(partes[0], partes[1], velocidad = 0.0, inclinacion = 0.0) else null
    }
}.filter { it.isNotEmpty() }

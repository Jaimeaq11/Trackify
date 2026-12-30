package com.example.trackifyandroidstudio

import android.content.Context
import androidx.annotation.ColorRes
import org.maplibre.android.MapLibre
import java.io.File
import kotlin.math.max

/** Lo común a todos los mapas y trazadas; el mapa de cada pantalla es un [MapaRuta]. */
object MapaRutaHelper {

    /** Llamar antes de inflar un layout que tenga un MapView. */
    fun inicializar(context: Context) {
        MapLibre.getInstance(context.applicationContext)
        borrarMapaAntiguo(context)
    }

    /** Los cuadros que guardaba la librería de mapas anterior (osmdroid): ya no los lee nadie y ocupan sitio. */
    private fun borrarMapaAntiguo(context: Context) {
        listOfNotNull(context.filesDir, context.getExternalFilesDir(null))
            .map { File(it, "osmdroid") }
            .filter { it.exists() }
            .forEach { carpeta -> Thread { carpeta.deleteRecursively() }.start() }
    }

    /** Quita los puntos sin señal GPS (el ESP32 manda 0,0 mientras no tiene fix). */
    fun puntosValidos(puntos: List<PuntoResponse>): List<PuntoResponse> =
        puntos.filter { hayGps(it.latitud, it.longitud) }

    @ColorRes
    fun colorPorTumbada(inclinacion: Double): Int = COLORES[franja(inclinacion)]

    /** De 0 (casi recto) a 3 (más de 40°). */
    fun franja(inclinacion: Double): Int = when {
        inclinacion < 15 -> 0
        inclinacion < 30 -> 1
        inclinacion < 40 -> 2
        else -> 3
    }

    private val COLORES = listOf(R.color.tumbada_baja, R.color.tumbada_media, R.color.tumbada_alta, R.color.tumbada_extrema)
}

/**
 * Parte un tramo en trozos de un solo color: entre dos puntos manda la inclinación mayor de los dos, y los
 * seguidos del mismo color van juntos. Cada trozo empieza donde acaba el anterior, para que no queden huecos.
 */
fun tramosDeColor(tramo: List<PuntoResponse>): List<Pair<Int, List<PuntoResponse>>> {
    val trozos = mutableListOf<Pair<Int, MutableList<PuntoResponse>>>()
    for (i in 1 until tramo.size) {
        val color = MapaRutaHelper.colorPorTumbada(max(tramo[i - 1].inclinacion, tramo[i].inclinacion))
        if (trozos.lastOrNull()?.first != color) trozos += color to mutableListOf(tramo[i - 1])
        trozos.last().second += tramo[i]
    }
    return trozos
}

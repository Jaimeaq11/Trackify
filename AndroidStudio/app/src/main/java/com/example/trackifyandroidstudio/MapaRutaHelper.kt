package com.example.trackifyandroidstudio

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.modules.SqlTileWriter
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import kotlin.math.abs
import kotlin.math.min

/**
 * Todo lo del mapa de la trazada (osmdroid / OpenStreetMap):
 * preparar el mapa y pintar la ruta coloreada por tramos según la tumbada.
 */
object MapaRutaHelper {

    /** Configuración global de osmdroid: llamar antes de inflar el layout con el MapView. */
    fun inicializar(context: Context) {
        val config = Configuration.getInstance()
        config.load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        // OpenStreetMap exige que la app se identifique con un User-Agent propio:
        // con el nombre de paquete por defecto (com.example...) devuelve la imagen
        // de "Access blocked" en vez del mapa
        config.userAgentValue = "Trackify/1.0 (Android)"
        limpiarCacheBloqueadaUnaVez(context)
    }

    /**
     * Mapa estándar de OpenStreetMap con nombre propio. OSM devuelve la imagen de
     * "Access blocked" con un 200 OK, así que osmdroid la guardó en caché como si
     * fuera un mapa bueno; con otro nombre la caché empieza de cero.
     */
    private val MAPA_OSM = XYTileSource(
        "TrackifyOSM",
        0, 19, 256, ".png",
        arrayOf("https://tile.openstreetmap.org/"),
        "© OpenStreetMap contributors"
    )

    /**
     * Borra (una sola vez) los cuadros cacheados de las primeras pruebas:
     * los de "Access blocked" (fuente Mapnik) y los de "API KEY REQUIRED" (CARTO).
     */
    private fun limpiarCacheBloqueadaUnaVez(context: Context) {
        val prefs = context.getSharedPreferences("trackify_mapa", Context.MODE_PRIVATE)
        if (prefs.getBoolean("cache_limpiada_v1", false)) return
        try {
            val cache = SqlTileWriter()
            cache.purgeCache("Mapnik")
            cache.purgeCache("CartoDarkMatter")
            cache.onDetach()
        } catch (_: Exception) {
            // Si no hay caché todavía no pasa nada
        }
        prefs.edit().putBoolean("cache_limpiada_v1", true).apply()
    }

    /**
     * Mapa OSM apagado (y oscurecido si la app va en modo oscuro) y sin botones de zoom.
     * - interactivo = true: se arrastra y se hace zoom con los dedos (pantalla completa).
     * - interactivo = false: vista previa fija (detalle de ruta); los toques los
     *   recoge una capa encima para abrir el mapa grande.
     */
    @SuppressLint("ClickableViewAccessibility")
    fun prepararMapa(mapView: MapView, interactivo: Boolean) {
        mapView.setTileSource(MAPA_OSM)
        mapView.setMultiTouchControls(interactivo)
        mapView.isFlingEnabled = interactivo
        mapView.zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
        mapView.isTilesScaledToDpi = true
        mapView.overlayManager.tilesOverlay.setColorFilter(
            if (Ajustes.temaOscuro(mapView.context)) filtroOscuro() else filtroClaro()
        )
        mapView.minZoomLevel = 3.0
        mapView.maxZoomLevel = 19.0
        mapView.controller.setZoom(5.0)
        mapView.controller.setCenter(GeoPoint(40.0, -3.7)) // España mientras cargan los puntos

        if (!interactivo) {
            // La vista previa no se mueve: así no se pelea con el scroll de la pantalla
            mapView.setOnTouchListener { _, _ -> true }
        }
    }

    /** Vuelve a encuadrar la ruta entera (botón "centrar" del mapa grande). */
    fun centrarEnRuta(mapView: MapView, puntos: List<PuntoResponse>) {
        if (puntos.isEmpty()) return
        val density = mapView.context.resources.displayMetrics.density
        encuadrar(mapView, puntos.map { GeoPoint(it.latitud, it.longitud) }, density)
    }

    /** Casi sin color y con los grises más claros, para que mande la trazada. El blanco se queda blanco. */
    private fun filtroClaro() = ColorMatrixColorFilter(
        ColorMatrix().apply {
            setSaturation(0.15f)
            postConcat(escalar(0.6f, 102f))
        }
    )

    /** Lo mismo con el brillo del revés: fondo casi negro y calles y nombres en gris. */
    private fun filtroOscuro() = ColorMatrixColorFilter(
        ColorMatrix().apply {
            setSaturation(0f)
            postConcat(escalar(-0.75f, 208f))
        }
    )

    private fun escalar(factor: Float, suma: Float) = ColorMatrix(floatArrayOf(
        factor, 0f, 0f, 0f, suma,
        0f, factor, 0f, 0f, suma,
        0f, 0f, factor, 0f, suma,
        0f, 0f, 0f, 1f, 0f
    ))

    /** Quita los puntos sin señal GPS (el ESP32 manda 0,0 mientras no tiene fix). */
    fun puntosValidos(puntos: List<PuntoResponse>): List<PuntoResponse> =
        puntos.filter { abs(it.latitud) > 0.0001 || abs(it.longitud) > 0.0001 }

    @ColorRes
    fun colorPorTumbada(inclinacion: Double): Int = when {
        inclinacion < 15 -> R.color.tumbada_baja
        inclinacion < 30 -> R.color.tumbada_media
        inclinacion < 40 -> R.color.tumbada_alta
        else -> R.color.tumbada_extrema
    }

    /**
     * Pinta la trazada: cada tramo entre dos puntos toma el color de la tumbada máxima
     * de ese tramo. Los tramos seguidos del mismo color se juntan en una sola línea
     * para no cargar el mapa con miles de overlays. Donde no hubo GPS, o hay un salto
     * imposible, la línea se corta.
     */
    fun pintarTrazada(mapView: MapView, puntos: List<PuntoResponse>, margenDp: Int? = null) {
        val context = mapView.context
        val density = context.resources.displayMetrics.density
        mapView.overlays.clear()
        val tramos = tramosDe(puntos)
        if (tramos.isEmpty()) return

        val geoTramos = tramos.map { tramo -> tramo.map { GeoPoint(it.latitud, it.longitud) } }

        // Debajo de todo, la misma línea más ancha y del color del fondo: la separa del mapa
        geoTramos.forEach { mapView.overlays.add(crearLinea(mapView, it, R.color.md_theme_surface, 9 * density)) }

        tramos.zip(geoTramos).forEach { (tramo, geo) ->
            var tramoActual = mutableListOf(geo[0])
            var colorActual = -1
            for (i in 1 until tramo.size) {
                val color = colorPorTumbada(maxOf(tramo[i - 1].inclinacion, tramo[i].inclinacion))
                if (colorActual != -1 && color != colorActual) {
                    mapView.overlays.add(crearLinea(mapView, tramoActual, colorActual, 6 * density))
                    tramoActual = mutableListOf(geo[i - 1])
                }
                colorActual = color
                tramoActual.add(geo[i])
            }
            if (colorActual != -1) {
                mapView.overlays.add(crearLinea(mapView, tramoActual, colorActual, 6 * density))
            }
        }

        // Salida hueca y llegada rellena
        val geo = geoTramos.flatten()
        mapView.overlays.add(crearMarca(mapView, geo.first(), R.color.md_theme_surface, R.color.md_theme_onSurface, density))
        if (geo.size > 1) {
            mapView.overlays.add(crearMarca(mapView, geo.last(), R.color.md_theme_onSurface, R.color.md_theme_surface, density))
        }

        encuadrar(mapView, geo, density, margenDp)
        mapView.invalidate()
    }

    /** Señala en el mapa el momento elegido en la gráfica (solo uno a la vez). */
    fun marcarPunto(mapView: MapView, punto: PuntoResponse) {
        mapView.overlays.removeAll { it is Marker && it.id == PUNTO_ELEGIDO }
        val marca = crearMarca(
            mapView, GeoPoint(punto.latitud, punto.longitud), R.color.acento_mapa, R.color.md_theme_surface,
            mapView.context.resources.displayMetrics.density
        )
        marca.id = PUNTO_ELEGIDO
        mapView.overlays.add(marca)
        mapView.invalidate()
    }

    private const val PUNTO_ELEGIDO = "elegido"

    private fun crearLinea(mapView: MapView, puntos: List<GeoPoint>, @ColorRes color: Int, ancho: Float) =
        Polyline(mapView).apply {
            setPoints(puntos)
            outlinePaint.color = ContextCompat.getColor(mapView.context, color)
            outlinePaint.strokeWidth = ancho
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
            outlinePaint.isAntiAlias = true
            infoWindow = null
        }

    private fun crearMarca(mapView: MapView, punto: GeoPoint, @ColorRes relleno: Int, @ColorRes borde: Int, density: Float): Marker {
        val ctx = mapView.context
        val tam = (16 * density).toInt()
        val circulo = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(ContextCompat.getColor(ctx, relleno))
            setStroke((3 * density).toInt(), ContextCompat.getColor(ctx, borde))
            setSize(tam, tam)
        }
        return Marker(mapView).apply {
            position = punto
            icon = circulo
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            infoWindow = null
            setOnMarkerClickListener { _, _ -> true } // sin bocadillo al tocarla
        }
    }

    /** Ajusta el zoom para que se vea la ruta entera (espera a que el mapa tenga tamaño). */
    private fun encuadrar(mapView: MapView, geo: List<GeoPoint>, density: Float, margenDp: Int? = null) {
        val accion = {
            if (geo.size == 1) {
                mapView.controller.setZoom(16.0)
                mapView.controller.setCenter(geo[0])
            } else {
                val caja = BoundingBox.fromGeoPointsSafe(geo)
                val margen = margenDp?.let { it * density } ?: (min(mapView.width, mapView.height) * 0.16f)
                mapView.zoomToBoundingBox(caja, false, margen.toInt())
            }
        }
        if (mapView.isLayoutOccurred) accion() else mapView.addOnFirstLayoutListener { _, _, _, _, _ -> accion() }
    }
}

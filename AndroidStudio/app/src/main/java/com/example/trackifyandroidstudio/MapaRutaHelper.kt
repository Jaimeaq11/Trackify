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
     * Mapa OSM (oscurecido si la app va en modo oscuro) y sin botones de zoom.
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
            if (Ajustes.temaOscuro(mapView.context)) filtroModoOscuro() else null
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

    /**
     * Modo oscuro para el mapa claro de OSM: invierte el brillo (fondo oscuro,
     * textos claros) y gira el tono 180° para recuperar los colores originales
     * (el agua sigue azul, los parques verdes). Al final lo atenúa un poco para
     * que la trazada de colores destaque.
     */
    private fun filtroModoOscuro(): ColorMatrixColorFilter {
        val invertir = ColorMatrix(floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        ))

        // Rotación de tono de 180° (cos = -1, sin = 0) con los pesos de luminancia estándar
        val lr = 0.213f; val lg = 0.715f; val lb = 0.072f
        val c = -1f
        val girarTono = ColorMatrix(floatArrayOf(
            lr + c * (1 - lr), lg + c * (-lg), lb + c * (-lb), 0f, 0f,
            lr + c * (-lr), lg + c * (1 - lg), lb + c * (-lb), 0f, 0f,
            lr + c * (-lr), lg + c * (-lg), lb + c * (1 - lb), 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        ))

        val atenuar = ColorMatrix().apply { setScale(0.85f, 0.85f, 0.85f, 1f) }

        return ColorMatrixColorFilter(invertir.apply {
            postConcat(girarTono)
            postConcat(atenuar)
        })
    }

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
     * para no cargar el mapa con miles de overlays.
     */
    fun pintarTrazada(mapView: MapView, puntos: List<PuntoResponse>) {
        val context = mapView.context
        val density = context.resources.displayMetrics.density
        mapView.overlays.clear()
        if (puntos.isEmpty()) return

        val geo = puntos.map { GeoPoint(it.latitud, it.longitud) }

        var tramoActual = mutableListOf(geo[0])
        var colorActual = -1
        for (i in 1 until puntos.size) {
            val color = colorPorTumbada(maxOf(puntos[i - 1].inclinacion, puntos[i].inclinacion))
            if (colorActual != -1 && color != colorActual) {
                mapView.overlays.add(crearLinea(mapView, tramoActual, colorActual, density))
                tramoActual = mutableListOf(geo[i - 1])
            }
            colorActual = color
            tramoActual.add(geo[i])
        }
        if (colorActual != -1) {
            mapView.overlays.add(crearLinea(mapView, tramoActual, colorActual, density))
        }

        // Marcas de inicio (verde de marca) y fin (color del texto)
        mapView.overlays.add(crearMarca(mapView, geo.first(), R.color.md_theme_secondary, density))
        if (geo.size > 1) {
            mapView.overlays.add(crearMarca(mapView, geo.last(), R.color.md_theme_onSurface, density))
        }

        encuadrar(mapView, geo, density)
        mapView.invalidate()
    }

    private fun crearLinea(mapView: MapView, puntos: List<GeoPoint>, @ColorRes color: Int, density: Float) =
        Polyline(mapView).apply {
            setPoints(puntos)
            outlinePaint.color = ContextCompat.getColor(mapView.context, color)
            outlinePaint.strokeWidth = 5 * density
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
            outlinePaint.isAntiAlias = true
            infoWindow = null
        }

    private fun crearMarca(mapView: MapView, punto: GeoPoint, @ColorRes color: Int, density: Float): Marker {
        val ctx = mapView.context
        val tam = (14 * density).toInt()
        val circulo = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(ContextCompat.getColor(ctx, color))
            setStroke((2 * density).toInt(), ContextCompat.getColor(ctx, R.color.md_theme_surface))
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
    private fun encuadrar(mapView: MapView, geo: List<GeoPoint>, density: Float) {
        val accion = {
            if (geo.size == 1) {
                mapView.controller.setZoom(16.0)
                mapView.controller.setCenter(geo[0])
            } else {
                val caja = BoundingBox.fromGeoPointsSafe(geo)
                mapView.zoomToBoundingBox(caja, false, (32 * density).toInt())
            }
        }
        if (mapView.isLayoutOccurred) accion() else mapView.addOnFirstLayoutListener { _, _, _, _, _ -> accion() }
    }
}

package com.example.trackifyandroidstudio

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.PointF
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.google.gson.JsonObject
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdate
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression.get
import org.maplibre.android.style.expressions.Expression.toColor
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleOpacity
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.lineCap
import org.maplibre.android.style.layers.PropertyFactory.lineColor
import org.maplibre.android.style.layers.PropertyFactory.lineJoin
import org.maplibre.android.style.layers.PropertyFactory.lineSortKey
import org.maplibre.android.style.layers.PropertyFactory.lineWidth
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import kotlin.math.max
import kotlin.math.min

/**
 * El mapa de una pantalla con la trazada de una ruta encima (MapLibre con los datos de OpenFreeMap).
 * El fondo se dibuja con nuestro estilo, claro u oscuro: assets/mapa, que sale de herramientas/generar-estilo-mapa.py.
 *
 * Crearlo en onCreate, después de setContentView: desde ahí sigue solo el ciclo de vida de la pantalla.
 * El mapa tarda en estar listo; lo que se le pida antes se hace en cuanto lo está.
 *
 * - interactivo = true: se arrastra y se hace zoom con los dedos (pantalla completa).
 * - interactivo = false: vista previa fija, para que no se pelee con el scroll de la pantalla.
 */
@SuppressLint("ClickableViewAccessibility")
class MapaRuta(
    private val vista: MapView,
    pantalla: LifecycleOwner,
    interactivo: Boolean,
    /** Píxeles de abajo que tapan los controles: la ruta se encuadra por encima. */
    private val tapadoAbajo: () -> Int = { 0 }
) : DefaultLifecycleObserver {

    private val contexto = vista.context
    private val densidad = contexto.resources.displayMetrics.density
    private var listo: Pair<MapLibreMap, Style>? = null
    private val pendientes = mutableListOf<(MapLibreMap, Style) -> Unit>()
    private var cerrado = false

    init {
        vista.onCreate(null)
        if (!interactivo) vista.setOnTouchListener { _, _ -> true }
        vista.getMapAsync { mapa ->
            mapa.uiSettings.apply {
                setAllGesturesEnabled(false)
                isScrollGesturesEnabled = interactivo
                isZoomGesturesEnabled = interactivo
                isDoubleTapGesturesEnabled = interactivo
                isQuickZoomGesturesEnabled = interactivo
                isCompassEnabled = false
                // La atribución es un texto nuestro en cada pantalla
                isLogoEnabled = false
                isAttributionEnabled = false
            }
            mapa.setMinZoomPreference(2.0)
            mapa.setMaxZoomPreference(18.0)
            // Un nivel más de detalle: si no, en una ruta larga no salían las carreteras de montaña
            mapa.setTileLodZoomShift(1.0)
            mapa.cameraPosition = CameraPosition.Builder().target(LatLng(40.0, -3.7)).zoom(4.0).build() // España mientras carga
            val tema = if (Ajustes.temaOscuro(contexto)) "oscuro" else "claro"
            mapa.setStyle(Style.Builder().fromUri("asset://mapa/$tema.json")) { estilo ->
                if (cerrado) return@setStyle
                ponerCapas(estilo)
                listo = mapa to estilo
                pendientes.forEach { it(mapa, estilo) }
                pendientes.clear()
            }
        }
        pantalla.lifecycle.addObserver(this)
    }

    override fun onStart(owner: LifecycleOwner) = vista.onStart()
    override fun onResume(owner: LifecycleOwner) = vista.onResume()
    override fun onPause(owner: LifecycleOwner) = vista.onPause()
    override fun onStop(owner: LifecycleOwner) = vista.onStop()
    override fun onDestroy(owner: LifecycleOwner) {
        cerrado = true
        listo = null
        pendientes.clear()
        vista.onDestroy()
    }

    private fun cuandoEsteListo(accion: (MapLibreMap, Style) -> Unit) {
        val (mapa, estilo) = listo ?: run {
            if (!cerrado) pendientes += accion
            return
        }
        accion(mapa, estilo)
    }

    /** De abajo a arriba: borde del color del fondo, trazada, salida y llegada, y el punto que se ha tocado. */
    private fun ponerCapas(estilo: Style) {
        listOf(TRAZADA, MARCAS, ELEGIDO, POSICION).forEach { estilo.addSource(GeoJsonSource(it)) }
        val redondeada = arrayOf(lineCap(Property.LINE_CAP_ROUND), lineJoin(Property.LINE_JOIN_ROUND))
        estilo.addLayer(
            LineLayer("borde", TRAZADA).withProperties(*redondeada, lineColor(color(R.color.md_theme_surface)), lineWidth(9f))
        )
        estilo.addLayer(
            LineLayer("trazada", TRAZADA).withProperties(
                *redondeada, lineColor(toColor(get(RELLENO))), lineWidth(6f), lineSortKey(get(ORDEN))
            )
        )
        estilo.addLayer(
            CircleLayer("marcas", MARCAS).withProperties(
                circleRadius(5f), circleStrokeWidth(3f),
                circleColor(toColor(get(RELLENO))), circleStrokeColor(toColor(get(BORDE)))
            )
        )
        estilo.addLayer(
            CircleLayer("elegido-halo", ELEGIDO).withProperties(
                circleRadius(19f), circleOpacity(0.25f), circleColor(color(R.color.acento_mapa))
            )
        )
        estilo.addLayer(
            CircleLayer("elegido", ELEGIDO).withProperties(
                circleRadius(8f), circleStrokeWidth(3f),
                circleColor(color(R.color.acento_mapa)), circleStrokeColor(color(R.color.md_theme_surface))
            )
        )
        estilo.addLayer(
            CircleLayer("posicion-halo", POSICION).withProperties(
                circleRadius(22f), circleOpacity(0.22f), circleColor(color(R.color.acento_mapa))
            )
        )
        estilo.addLayer(
            CircleLayer("posicion", POSICION).withProperties(
                circleRadius(7f), circleStrokeWidth(3f),
                circleColor(color(R.color.acento_mapa)), circleStrokeColor(Color.WHITE)
            )
        )
    }

    /**
     * Dónde está el móvil o el dispositivo ahora (Grabar, antes de salir), con el mapa siguiéndolo. Si no es exacta (es de hace rato)
     * solo se centra: el punto diría "estás aquí" sin saberlo.
     */
    fun ponerPosicion(latitud: Double, longitud: Double, exacta: Boolean) = cuandoEsteListo { mapa, estilo ->
        val punto = if (exacta) listOf(Feature.fromGeometry(Point.fromLngLat(longitud, latitud))) else emptyList()
        estilo.getSourceAs<GeoJsonSource>(POSICION)?.setGeoJson(FeatureCollection.fromFeatures(punto))
        val cambio = CameraUpdateFactory.newLatLngZoom(LatLng(latitud, longitud), ZOOM_POSICION)
        if (mapa.cameraPosition.zoom < ZOOM_POSICION - 1) mapa.moveCamera(cambio) else mapa.animateCamera(cambio)
    }

    /**
     * Pinta la trazada con el color de la inclinación de cada tramo y encuadra la ruta. Donde no hubo GPS, o hay
     * un salto imposible, la línea se corta. margenDp: aire alrededor de la ruta; si no, una parte de lo que mida el mapa.
     */
    fun pintarTrazada(puntos: List<PuntoResponse>, margenDp: Int? = null) {
        val tramos = tramosDe(puntos)
        if (tramos.isEmpty()) return
        val lineas = tramos.flatMap { tramosDeColor(it) }.map { (franja, tramo) ->
            // Los de más inclinación, encima: en una curva corta los tapaban los extremos de los de al lado
            val datos = propiedades(RELLENO to franja).apply { addProperty(ORDEN, tramo.maxOf { it.inclinacion }) }
            Feature.fromGeometry(LineString.fromLngLats(tramo.map { it.enMapa() }), datos)
        }
        // Salida hueca y llegada rellena
        val validos = tramos.flatten()
        val marcas = mutableListOf(marca(validos.first(), R.color.md_theme_surface, R.color.md_theme_onSurface))
        if (validos.size > 1) marcas += marca(validos.last(), R.color.md_theme_onSurface, R.color.md_theme_surface)

        cuandoEsteListo { mapa, estilo ->
            estilo.getSourceAs<GeoJsonSource>(TRAZADA)?.setGeoJson(FeatureCollection.fromFeatures(lineas))
            estilo.getSourceAs<GeoJsonSource>(MARCAS)?.setGeoJson(FeatureCollection.fromFeatures(marcas))
            encuadrar(mapa, validos, margenDp, animar = false)
        }
    }

    /**
     * El recorrido de una ruta publicada (tramosPublicos), en un solo color: a los demás no se les dice dónde se inclinó. Sin salida
     * ni llegada: donde empieza la línea puede ser el borde de un sitio oculto.
     */
    fun pintarTramos(tramos: List<List<PuntoResponse>>, margenDp: Int? = null) {
        if (tramos.isEmpty()) return
        val lineas = tramos.filter { it.size > 1 }.map { tramo ->
            val datos = propiedades(RELLENO to R.color.acento_mapa).apply { addProperty(ORDEN, 0) }
            Feature.fromGeometry(LineString.fromLngLats(tramo.map { it.enMapa() }), datos)
        }
        cuandoEsteListo { mapa, estilo ->
            estilo.getSourceAs<GeoJsonSource>(TRAZADA)?.setGeoJson(FeatureCollection.fromFeatures(lineas))
            estilo.getSourceAs<GeoJsonSource>(MARCAS)?.setGeoJson(FeatureCollection.fromFeatures(emptyList<Feature>()))
            encuadrar(mapa, tramos.flatten(), margenDp, animar = false)
        }
    }

    /** Vuelve a encuadrar la ruta entera (botón "centrar" del mapa grande). */
    fun centrarEnRuta(puntos: List<PuntoResponse>) {
        if (puntos.isNotEmpty()) cuandoEsteListo { mapa, _ -> encuadrar(mapa, puntos, null, animar = true) }
    }

    /** Señala el punto que se ha tocado (solo uno a la vez), o ninguno. */
    fun marcarPunto(punto: PuntoResponse?) = cuandoEsteListo { _, estilo ->
        estilo.getSourceAs<GeoJsonSource>(ELEGIDO)
            ?.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(punto).map { Feature.fromGeometry(it.enMapa()) }))
    }

    /** Lleva el mapa a un punto, cerca. */
    fun irA(punto: PuntoResponse) = cuandoEsteListo { mapa, _ ->
        // Después del encuadre de la ruta, que también espera a que el mapa tenga tamaño
        vista.post {
            if (!cerrado) mapa.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(punto.latitud, punto.longitud), ZOOM_CURVA))
        }
    }

    /**
     * Para elegir un sitio: lo elegido es siempre el centro del mapa, así que el zoom con los dedos no lo mueve. [alMover] recibe el
     * centro cada vez que cambia y cuántos píxeles mide un metro, para dibujar la distancia encima; dedo = false si lo ha movido la app.
     */
    fun elegirCentro(alMover: (latitud: Double, longitud: Double, zoom: Double, pixelesPorMetro: Float, dedo: Boolean) -> Unit) =
        cuandoEsteListo { mapa, _ ->
            var dedo = false
            fun avisar() {
                val centro = mapa.cameraPosition.target ?: return
                // Cuánto ocupa un kilómetro hacia el norte: así no depende de la densidad de la pantalla
                val norte = LatLng(centro.latitude + 1 / KM_POR_GRADO, centro.longitude)
                val km = mapa.projection.toScreenLocation(centro).y - mapa.projection.toScreenLocation(norte).y
                alMover(centro.latitude, centro.longitude, mapa.cameraPosition.zoom, km / 1000, dedo)
            }
            fun fijarZoom() {
                mapa.uiSettings.focalPoint = PointF(vista.width / 2f, vista.height / 2f)
            }
            fijarZoom()
            vista.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                fijarZoom()
                avisar()
            }
            mapa.addOnCameraMoveStartedListener { motivo ->
                dedo = motivo == MapLibreMap.OnCameraMoveStartedListener.REASON_API_GESTURE
            }
            mapa.addOnCameraMoveListener { avisar() }
            mapa.addOnCameraIdleListener {
                avisar()
                dedo = false
            }
            avisar()
        }

    fun centrarEn(latitud: Double, longitud: Double, zoom: Double) = cuandoEsteListo { mapa, _ ->
        mapa.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(latitud, longitud), zoom))
    }

    /** Avisa de cada toque, en píxeles de la vista. */
    fun alTocar(accion: (Float, Float) -> Unit) = cuandoEsteListo { mapa, _ ->
        mapa.addOnMapClickListener { lugar ->
            val pixel = mapa.projection.toScreenLocation(lugar)
            accion(pixel.x, pixel.y)
            true
        }
    }

    /** Avisa mientras el mapa se mueve (quieto = false) y cuando se para, para recolocar lo que va encima. */
    fun alMover(accion: (quieto: Boolean) -> Unit) = cuandoEsteListo { mapa, _ ->
        mapa.addOnCameraMoveListener { accion(false) }
        mapa.addOnCameraIdleListener { accion(true) }
    }

    /** Dónde cae cada punto en la vista, en píxeles; null si el mapa aún no está listo. */
    fun enPantalla(puntos: List<PuntoResponse>): List<Pair<Float, Float>>? {
        val proyeccion = listo?.first?.projection ?: return null
        return puntos.map { p -> proyeccion.toScreenLocation(LatLng(p.latitud, p.longitud)).let { it.x to it.y } }
    }

    /** Espera a que el mapa tenga tamaño: sin él no se puede calcular el zoom. */
    private fun encuadrar(mapa: MapLibreMap, puntos: List<PuntoResponse>, margenDp: Int?, animar: Boolean) {
        vista.post {
            if (cerrado || vista.width == 0 || vista.height == 0) return@post
            val norte = puntos.maxOf { it.latitud }
            val sur = puntos.minOf { it.latitud }
            val este = puntos.maxOf { it.longitud }
            val oeste = puntos.minOf { it.longitud }
            val cambio: CameraUpdate = if (norte - sur < CASI_NADA && este - oeste < CASI_NADA) {
                CameraUpdateFactory.newLatLngZoom(LatLng(norte, este), 15.0) // no se ha movido del sitio
            } else {
                val margen = margenDp?.let { it * densidad } ?: (min(vista.width, vista.height) * 0.16f)
                CameraUpdateFactory.newLatLngBounds(
                    LatLngBounds.from(norte, este, sur, oeste),
                    margen.toInt(), margen.toInt(), margen.toInt(), max(margen.toInt(), tapadoAbajo())
                )
            }
            if (animar) mapa.animateCamera(cambio) else mapa.moveCamera(cambio)
        }
    }

    private fun PuntoResponse.enMapa(): Point = Point.fromLngLat(longitud, latitud)

    private fun marca(punto: PuntoResponse, @ColorRes relleno: Int, @ColorRes borde: Int): Feature =
        Feature.fromGeometry(punto.enMapa(), propiedades(RELLENO to relleno, BORDE to borde))

    private fun propiedades(vararg colores: Pair<String, Int>) = JsonObject().apply {
        colores.forEach { (nombre, recurso) ->
            addProperty(nombre, String.format("#%06X", color(recurso) and 0xFFFFFF))
        }
    }

    private fun color(@ColorRes recurso: Int): Int = ContextCompat.getColor(contexto, recurso)

    private companion object {
        const val TRAZADA = "trackify-trazada"
        const val MARCAS = "trackify-marcas"
        const val ELEGIDO = "trackify-elegido"
        const val POSICION = "trackify-posicion"
        /** Se ven las calles de alrededor y por dónde se sale. Algo más de 14: justo ahí empiezan a salir los caminos. */
        const val ZOOM_POSICION = 14.2
        /** Se ve la curva con el tramo de antes y el de después, para saber en qué parte de la ruta está. */
        const val ZOOM_CURVA = 13.5
        const val KM_POR_GRADO = 111.2
        const val RELLENO = "relleno"
        const val BORDE = "borde"
        const val ORDEN = "orden"
        /** En grados: unos 10 metros. */
        const val CASI_NADA = 0.0001
    }
}

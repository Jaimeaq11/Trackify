package com.example.trackifyandroidstudio

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import kotlin.math.cos

/** "← 38° · 42° →". Un lado sin medir no sale; sin ninguno, null. */
fun inclinacionParaCompartir(izquierda: Double, derecha: Double): String? = listOfNotNull(
    "← ${Formato.gradosEnteros(izquierda)}".takeIf { izquierda > 0 },
    "${Formato.gradosEnteros(derecha)} →".takeIf { derecha > 0 }
).joinToString(" · ").ifEmpty { null }

/** El alto que pide la forma de la ruta a ese ancho, para no dejar un hueco vacío encima y debajo. */
fun altoTrazada(puntos: List<PuntoTrazada>, ancho: Int, minimo: Int, maximo: Int): Int {
    if (puntos.isEmpty()) return minimo
    val este = (puntos.maxOf { it.longitud } - puntos.minOf { it.longitud }) * cos(Math.toRadians(puntos[0].latitud))
    val norte = puntos.maxOf { it.latitud } - puntos.minOf { it.latitud }
    if (norte <= 0) return minimo
    if (este <= 0) return maximo
    return (ancho * norte / este).coerceIn(minimo.toDouble(), maximo.toDouble()).toInt()
}

/** La ruta en una imagen para compartir: trazada y datos, sin mapa. Sale igual en todos los móviles y siempre en oscuro. */
object ImagenRuta {

    private const val ANCHO_DP = 360
    private const val ALTO_DP = 450
    private const val PIXELES_POR_DP = 3 // 1080 × 1350

    /** Solo la trazada y los datos, en blanco y sin fondo: para ponerla encima de una foto o un vídeo propios. */
    fun crearSinFondo(context: Context, ruta: RutaResponse, puntos: List<PuntoResponse>): Bitmap {
        val vista = LayoutInflater.from(contextoFijo(context)).inflate(R.layout.imagen_ruta_sin_fondo, null)
        vista.findViewById<TextView>(R.id.tvPegatinaDistancia).text = Formato.distancia(ruta.distanciaKm)
        vista.findViewById<TextView>(R.id.tvPegatinaTiempo).text = Formato.duracionCorta(ruta.duracionSegundos)
        val inclinacion = inclinacionParaCompartir(ruta.inclinacionMaxIzquierda, ruta.inclinacionMaxDerecha)
        vista.findViewById<TextView>(R.id.tvPegatinaInclinacion).text = inclinacion
        vista.findViewById<View>(R.id.grupoPegatinaInclinacion).isVisible = inclinacion != null
        val trazada = trazadaDe(puntos)
        vista.findViewById<TrazadaView>(R.id.trazadaPegatina).apply {
            grosorDp = 7f
            conBorde = true
            updateLayoutParams {
                height = altoTrazada(trazada, width, 60 * PIXELES_POR_DP, 260 * PIXELES_POR_DP)
            }
            pintar(trazada)
        }
        return dibujar(vista, View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
    }

    fun crear(context: Context, ruta: RutaResponse, puntos: List<PuntoResponse>): Bitmap {
        val vista = LayoutInflater.from(contextoFijo(context)).inflate(R.layout.imagen_ruta, null)
        vista.findViewById<TextView>(R.id.tvImagenNombre).text = ruta.nombre
        vista.findViewById<TextView>(R.id.tvImagenFecha).text = Formato.fecha(ruta.fecha)
        vista.findViewById<TrazadaView>(R.id.trazadaImagen).apply {
            grosorDp = 5f
            pintar(trazadaDe(puntos))
        }
        pintarCifras(
            listOf(R.id.cifra1, R.id.cifra2, R.id.cifra3, R.id.cifra4).map { vista.findViewById<View>(it) },
            listOf(
                "Distancia" to Formato.distancia(ruta.distanciaKm),
                "En marcha" to Formato.duracionCorta(ruta.duracionSegundos),
                "Máx. izquierda" to Formato.maxima(ruta.inclinacionMaxIzquierda),
                "Máx. derecha" to Formato.maxima(ruta.inclinacionMaxDerecha)
            )
        )

        return dibujar(vista, View.MeasureSpec.makeMeasureSpec(ALTO_DP * PIXELES_POR_DP, View.MeasureSpec.EXACTLY))
    }

    private fun dibujar(vista: View, medidaAlto: Int): Bitmap {
        val ancho = ANCHO_DP * PIXELES_POR_DP
        vista.layoutParams = FrameLayout.LayoutParams(ancho, FrameLayout.LayoutParams.WRAP_CONTENT)
        vista.measure(View.MeasureSpec.makeMeasureSpec(ancho, View.MeasureSpec.EXACTLY), medidaAlto)
        val alto = vista.measuredHeight
        vista.layout(0, 0, ancho, alto)
        return Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888).also { vista.draw(Canvas(it)) }
    }

    /** Ni el tema, ni el tamaño de letra, ni la pantalla del móvil cambian la imagen. */
    private fun contextoFijo(context: Context): Context {
        val config = Configuration(context.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
            densityDpi = 160 * PIXELES_POR_DP
            fontScale = 1f
        }
        return ContextThemeWrapper(context.createConfigurationContext(config), R.style.Theme_TrackifyAndroidStudio)
    }
}

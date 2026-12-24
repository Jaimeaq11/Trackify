package com.example.trackifyandroidstudio

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

/** Un punto de la trazada reducida que manda el servidor con cada ruta. */
data class PuntoTrazada(val latitud: Double, val longitud: Double, val inclinacion: Double)

/** "37.12345,-6.54321,12;…" → puntos. Lo que no se entienda se salta. */
fun leerTrazada(texto: String?): List<PuntoTrazada> = texto.orEmpty().split(';').mapNotNull { punto ->
    val partes = punto.split(',').mapNotNull { it.toDoubleOrNull() }
    if (partes.size == 3) PuntoTrazada(partes[0], partes[1], partes[2]) else null
}

/** La forma de una ruta, sin mapa: cada tramo con el color de su inclinación. */
class TrazadaView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private var puntos: List<PuntoTrazada> = emptyList()
    private var degradado = false
    private val camino = Path()
    private val pinta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    fun pintar(nuevos: List<PuntoTrazada>) {
        puntos = nuevos
        invalidate()
    }

    /** De adorno (iniciar sesión): más gruesa y pasando de un color a otro poco a poco, sin cortes. */
    fun pintarDeAdorno(nuevos: List<PuntoTrazada>) {
        degradado = true
        pinta.strokeWidth = 9f * resources.displayMetrics.density
        pintar(nuevos)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (puntos.size < 2) return
        // Un grado de longitud mide menos cuanto más lejos del ecuador: sin esto saldría estirada
        val estrecho = cos(Math.toRadians(puntos[0].latitud))
        val xs = puntos.map { it.longitud * estrecho }
        val ys = puntos.map { -it.latitud }
        val ancho = xs.max() - xs.min()
        val alto = ys.max() - ys.min()
        val libreX = width - paddingLeft - paddingRight
        val libreY = height - paddingTop - paddingBottom
        val escala = min(libreX / max(ancho, 1e-6), libreY / max(alto, 1e-6))
        val margenX = paddingLeft + (libreX - ancho * escala) / 2
        val margenY = paddingTop + (libreY - alto * escala) / 2
        fun x(i: Int) = (margenX + (xs[i] - xs.min()) * escala).toFloat()
        fun y(i: Int) = (margenY + (ys[i] - ys.min()) * escala).toFloat()

        if (degradado) {
            // Los tonos vivos también en claro: aquí no hay nada que leer, y los oscuros se ensucian al mezclarse
            fun color(i: Int) = ColorTumbada.argb(puntos[i].inclinacion, oscuro = true)
            for (i in 1 until puntos.size) {
                pinta.shader = LinearGradient(x(i - 1), y(i - 1), x(i), y(i), color(i - 1), color(i), Shader.TileMode.CLAMP)
                canvas.drawLine(x(i - 1), y(i - 1), x(i), y(i), pinta)
            }
            return
        }

        // Los tramos seguidos del mismo color van en un solo trazo
        camino.reset()
        camino.moveTo(x(0), y(0))
        var color = 0
        for (i in 1 until puntos.size) {
            val nuevo = MapaRutaHelper.colorPorTumbada(puntos[i].inclinacion)
            if (color != 0 && nuevo != color) {
                trazar(canvas, color)
                camino.reset()
                camino.moveTo(x(i - 1), y(i - 1))
            }
            color = nuevo
            camino.lineTo(x(i), y(i))
        }
        trazar(canvas, color)
    }

    private fun trazar(canvas: Canvas, color: Int) {
        pinta.color = ContextCompat.getColor(context, color)
        canvas.drawPath(camino, pinta)
    }
}

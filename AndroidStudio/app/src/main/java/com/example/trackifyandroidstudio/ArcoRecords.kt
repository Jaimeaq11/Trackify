package com.example.trackifyandroidstudio

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.google.android.material.color.MaterialColors
import kotlin.math.min
import com.google.android.material.R as M

/**
 * Las dos tumbadas récord en el mismo arco que el medidor de Grabar (de −60° a +60°): desde el centro hasta
 * la máxima de cada lado, cada tramo con su color.
 */
class ArcoRecords @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private var izquierda = 0.0
    private var derecha = 0.0

    private val dp = resources.displayMetrics.density
    private val grosor = 14 * dp
    private val pinta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = grosor
    }
    private val marca = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 3 * dp
        strokeCap = Paint.Cap.ROUND
        color = MaterialColors.getColor(this@ArcoRecords, M.attr.colorOnSurface)
    }
    private val ovalo = RectF()

    fun pintar(gradosIzquierda: Double, gradosDerecha: Double) {
        izquierda = gradosIzquierda.coerceIn(0.0, ESCALA)
        derecha = gradosDerecha.coerceIn(0.0, ESCALA)
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val ancho = min(MeasureSpec.getSize(widthMeasureSpec), (260 * dp).toInt())
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (ancho / 2 + grosor).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val radio = min(width.toFloat(), 260 * dp) / 2 - grosor
        val x = width / 2f
        val y = radio + grosor
        ovalo.set(x - radio, y - radio, x + radio, y + radio)
        pinta.color = MaterialColors.getColor(this, M.attr.colorSurfaceContainerHighest)
        canvas.drawArc(ovalo, -180f, 180f, false, pinta)

        TRAMOS.forEach { (desde, hasta, color) ->
            pinta.color = ContextCompat.getColor(context, color)
            if (derecha > desde) arco(canvas, desde, min(hasta, derecha))
            if (izquierda > desde) arco(canvas, -min(hasta, izquierda), -desde)
        }
        canvas.drawLine(x, y - radio - grosor / 2, x, y - radio + grosor / 2, marca)
    }

    /** En el Canvas 0° es a la derecha y −90° arriba. */
    private fun arco(canvas: Canvas, desde: Double, hasta: Double) = canvas.drawArc(
        ovalo, (-90 + desde * GRADOS_ARCO).toFloat(), ((hasta - desde) * GRADOS_ARCO).toFloat(), false, pinta
    )

    private companion object {
        const val ESCALA = 60.0
        const val GRADOS_ARCO = 1.5
        val TRAMOS = listOf(
            Triple(0.0, 15.0, R.color.tumbada_baja), Triple(15.0, 30.0, R.color.tumbada_media),
            Triple(30.0, 40.0, R.color.tumbada_alta), Triple(40.0, ESCALA, R.color.tumbada_extrema)
        )
    }
}

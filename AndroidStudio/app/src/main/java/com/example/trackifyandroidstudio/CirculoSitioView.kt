package com.example.trackifyandroidstudio

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat

/** Encima del mapa: el sitio elegido, que es siempre su centro, y lo que se oculta alrededor. El toque lo atraviesa. */
class CirculoSitioView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    var radioPx = 0f
        set(valor) {
            field = valor
            invalidate()
        }

    private val densidad = resources.displayMetrics.density
    private val azul = ContextCompat.getColor(context, R.color.acento_mapa)
    private val pinta = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val x = width / 2f
        val y = height / 2f
        relleno(azul, 50)
        canvas.drawCircle(x, y, radioPx, pinta)
        pinta.style = Paint.Style.STROKE
        pinta.strokeWidth = 2 * densidad
        pinta.alpha = 255
        canvas.drawCircle(x, y, radioPx, pinta)
        relleno(Color.WHITE, 255)
        canvas.drawCircle(x, y, 10 * densidad, pinta)
        relleno(azul, 255)
        canvas.drawCircle(x, y, 7 * densidad, pinta)
    }

    private fun relleno(color: Int, opacidad: Int) {
        pinta.style = Paint.Style.FILL
        pinta.color = color
        pinta.alpha = opacidad
    }
}

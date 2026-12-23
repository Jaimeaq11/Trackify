package com.example.trackifyandroidstudio

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import com.google.android.material.R as M
import com.google.android.material.color.MaterialColors
import kotlin.math.min

/**
 * Ondas que salen del icono de un pop up mientras se busca algo (ubicación o Bluetooth), como un radar.
 * Paradas no pintan nada, y con las animaciones de Android quitadas no llegan a salir.
 */
class OndasView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val pincel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(this@OndasView, M.attr.colorPrimary)
    }
    private val animador = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = CICLO_MS
        interpolator = LinearInterpolator()
        repeatCount = ValueAnimator.INFINITE
        addUpdateListener { invalidate() }
    }

    fun mover(si: Boolean) {
        if (si == animador.isStarted) return
        if (si && ValueAnimator.areAnimatorsEnabled()) animador.start() else animador.cancel()
        invalidate()
    }

    override fun onDetachedFromWindow() {
        animador.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!animador.isStarted) return
        val radioMaximo = min(width, height) / 2f
        repeat(ONDAS) { i ->
            val avance = (animador.animatedFraction + i / ONDAS.toFloat()) % 1f
            // Empiezan escondidas detrás del icono y se apagan al llegar al borde
            pincel.alpha = ((1f - avance) * OPACIDAD_MAXIMA).toInt()
            canvas.drawCircle(width / 2f, height / 2f, radioMaximo * (0.3f + 0.7f * avance), pincel)
        }
    }

    private companion object {
        const val ONDAS = 2
        const val CICLO_MS = 2_000L
        const val OPACIDAD_MAXIMA = 70
    }
}

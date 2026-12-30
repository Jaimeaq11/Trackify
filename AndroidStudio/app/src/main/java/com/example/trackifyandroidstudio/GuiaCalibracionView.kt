package com.example.trackifyandroidstudio

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import com.google.android.material.R as M
import com.google.android.material.color.MaterialColors
import kotlin.math.min

/**
 * Dibujo que enseña cómo poner la moto para calibrar: recta en el paso 1 e inclinándose a la derecha en el paso 2.
 * Se ve desde atrás a propósito: de frente, la derecha del piloto quedaría a la izquierda de la pantalla.
 * Es solo una guía, no la inclinación real de la moto.
 */
class GuiaCalibracionView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    enum class Postura {
        RECTA,

        /** Se inclina, se queda un momento y vuelve, en bucle. */
        INCLINANDOSE,

        /** Quieta e inclinada, mientras el dispositivo mide. */
        INCLINADA
    }

    private var postura = Postura.RECTA
    private var angulo = 0f
    private var animador: ValueAnimator? = null

    private val gris = MaterialColors.getColor(this, M.attr.colorOnSurfaceVariant)
    private val moto = DibujoMoto(context)
    private val franja = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.azul_texto)
        alpha = 70
    }
    private val suelo = trazo(2f)
    private val vertical = trazo(1.5f).apply { pathEffect = DashPathEffect(floatArrayOf(4f, 6f), 0f) }

    // Medidas en unidades del dibujo: el (0, 0) es donde la rueda toca el suelo y la y negativa va hacia arriba
    private val zonaBuena = Path().apply {
        moveTo(0f, 0f)
        // Android mide los ángulos desde la derecha: -90 es la vertical
        arcTo(RectF(-ALTO, -ALTO, ALTO, ALTO), -90f + ANGULO_MINIMO, ANGULO_MAXIMO - ANGULO_MINIMO)
        close()
    }

    fun mostrar(nueva: Postura) {
        if (nueva == postura) return
        postura = nueva
        animador?.cancel()
        animador = null
        val destino = if (nueva == Postura.RECTA) 0f else ANGULO_GUIA
        if (!ValueAnimator.areAnimatorsEnabled()) {
            angulo = destino
        } else if (nueva == Postura.INCLINANDOSE) {
            animador = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = CICLO_MS
                interpolator = LinearInterpolator()
                repeatCount = ValueAnimator.INFINITE
                addUpdateListener { girar(anguloEn(it.animatedFraction)) }
                start()
                // Si ya estaba inclinada (hay que repetir el paso) sigue desde ahí, sin dar un salto
                if (angulo > ANGULO_MINIMO) setCurrentFraction(FIN_INCLINAR)
            }
        } else {
            animador = ValueAnimator.ofFloat(angulo, destino).apply {
                duration = COLOCARSE_MS
                addUpdateListener { girar(it.animatedValue as Float) }
                start()
            }
        }
        invalidate()
    }

    private fun girar(grados: Float) {
        angulo = grados
        invalidate()
    }

    /** Con la app en segundo plano no gasta batería. */
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) animador?.resume() else animador?.pause()
    }

    override fun onDetachedFromWindow() {
        animador?.cancel()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val escala = min(width / ANCHO_DIBUJO, height / ALTO_DIBUJO)
        canvas.save()
        // Apoyado abajo, para que no se mueva cuando sale un aviso encima
        canvas.translate(width / 2f, height - MARGEN_SUELO * escala)
        canvas.scale(escala, escala)
        if (postura != Postura.RECTA) canvas.drawPath(zonaBuena, franja)
        canvas.drawLine(0f, 0f, 0f, -ALTO, vertical)
        canvas.drawLine(-104f, 1f, 104f, 1f, suelo)
        canvas.rotate(angulo)
        moto.pintar(canvas)
        canvas.restore()
    }

    private fun trazo(grosor: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gris
        style = Paint.Style.STROKE
        strokeWidth = grosor
        strokeCap = Paint.Cap.ROUND
    }

    internal companion object {
        const val ANGULO_MINIMO = 15f
        const val ANGULO_MAXIMO = 30f
        const val ANGULO_GUIA = 22f

        private const val CICLO_MS = 4_000L
        private const val COLOCARSE_MS = 300L

        // Partes del ciclo: recta, se inclina, se queda y vuelve
        private const val FIN_RECTA = 0.15f
        private const val FIN_INCLINAR = 0.45f
        private const val FIN_QUIETA = 0.8f

        private const val ALTO = 216f
        private const val ANCHO_DIBUJO = 260f
        private const val ALTO_DIBUJO = 231f
        private const val MARGEN_SUELO = 7f

        /** Inclinación del dibujo en cada momento del ciclo (0 a 1), arrancando y frenando con suavidad. */
        fun anguloEn(ciclo: Float): Float {
            val parte = when {
                ciclo <= FIN_RECTA -> 0f
                ciclo < FIN_INCLINAR -> (ciclo - FIN_RECTA) / (FIN_INCLINAR - FIN_RECTA)
                ciclo <= FIN_QUIETA -> 1f
                else -> (1f - ciclo) / (1f - FIN_QUIETA)
            }
            return ANGULO_GUIA * parte * parte * (3f - 2f * parte)
        }
    }
}

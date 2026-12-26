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

    private val fondo = MaterialColors.getColor(this, M.attr.colorSurface)
    private val oscuro = relleno(MaterialColors.getColor(this, M.attr.colorOnSurface))
    private val medio = relleno(MaterialColors.getColor(this, M.attr.colorOnSurfaceVariant))
    private val piloto = relleno(LUZ_TRASERA)
    private val hueco = relleno(fondo)
    private val franja = relleno(MaterialColors.getColor(this, M.attr.colorPrimary)).apply { alpha = 60 }
    private val miembro = trazo(medio.color, 13f)
    private val borde = trazo(fondo, 3f)
    private val bordeMiembro = trazo(fondo, 18f)
    private val suelo = trazo(medio.color, 2f)
    private val vertical = trazo(medio.color, 1.5f).apply { pathEffect = DashPathEffect(floatArrayOf(4f, 6f), 0f) }

    // Medidas en unidades del dibujo: el (0, 0) es donde la rueda toca el suelo y la y negativa va hacia arriba
    private val brazos = Path().apply {
        moveTo(-23f, -134f); lineTo(-42f, -114f); lineTo(-45f, -98f)
        moveTo(23f, -134f); lineTo(42f, -114f); lineTo(45f, -98f)
    }
    private val piernas = Path().apply {
        moveTo(-14f, -84f); lineTo(-32f, -64f); lineTo(-24f, -33f)
        moveTo(14f, -84f); lineTo(32f, -64f); lineTo(24f, -33f)
    }
    private val torso = Path().apply {
        moveTo(-30f, -136f)
        quadTo(-26f, -147f, -11f, -149f); lineTo(11f, -149f); quadTo(26f, -147f, 30f, -136f)
        lineTo(20f, -84f); lineTo(-20f, -84f); close()
    }
    private val colin = Path().apply {
        moveTo(-22f, -90f); quadTo(0f, -96f, 22f, -90f)
        lineTo(13f, -61f); quadTo(0f, -56f, -13f, -61f); close()
    }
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
        canvas.drawLine(-90f, 1f, 90f, 1f, suelo)
        canvas.rotate(angulo)
        pintarMoto(canvas)
        canvas.restore()
    }

    private fun pintarMoto(canvas: Canvas) {
        // Manillar y retrovisores
        canvas.drawRoundRect(-58f, -102f, 58f, -94f, 4f, 4f, oscuro)
        for (lado in intArrayOf(-1, 1)) {
            canvas.drawLine(lado * 48f, -98f, lado * 56f, -116f, trazoRetrovisor)
            canvas.drawOval(lado * 58f - 9f, -124f, lado * 58f + 9f, -113f, oscuro)
        }
        // Rueda, con su banda de rodadura
        canvas.drawRoundRect(-11f, -64f, 11f, 0f, 10f, 10f, oscuro)
        canvas.drawLine(0f, -46f, 0f, -5f, borde)
        // Piernas y estriberas, por delante de la rueda
        canvas.drawPath(piernas, bordeMiembro)
        canvas.drawPath(piernas, miembro)
        canvas.drawRoundRect(-33f, -34f, -14f, -26f, 4f, 4f, oscuro)
        canvas.drawRoundRect(14f, -34f, 33f, -26f, 4f, 4f, oscuro)
        // Piloto
        canvas.drawPath(brazos, bordeMiembro)
        canvas.drawPath(brazos, miembro)
        conBorde(canvas, torso, medio)
        canvas.drawCircle(0f, -166f, 22f, hueco)
        canvas.drawCircle(0f, -166f, 19.5f, oscuro)
        // Franja del casco: una raya horizontal parecía una boca y que el piloto miraba de frente
        canvas.drawLine(0f, -181f, 0f, -153f, borde)
        // Colín, con la luz y la matrícula
        conBorde(canvas, colin, oscuro)
        canvas.drawRoundRect(-12f, -84f, 12f, -77f, 3.5f, 3.5f, piloto)
        canvas.drawRoundRect(-8f, -72f, 8f, -63f, 1.5f, 1.5f, hueco)
    }

    private val trazoRetrovisor = trazo(oscuro.color, 3f)

    private fun conBorde(canvas: Canvas, forma: Path, pincel: Paint) {
        canvas.drawPath(forma, borde)
        canvas.drawPath(forma, pincel)
    }

    private fun relleno(tono: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tono }

    private fun trazo(tono: Int, grosor: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = tono
        style = Paint.Style.STROKE
        strokeWidth = grosor
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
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

        private const val ALTO = 205f
        private const val ANCHO_DIBUJO = 212f
        private const val ALTO_DIBUJO = 215f
        private const val MARGEN_SUELO = 5f
        private val LUZ_TRASERA = 0xFFE24B4A.toInt()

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

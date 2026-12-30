package com.example.trackifyandroidstudio

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.google.android.material.color.MaterialColors
import kotlin.math.min
import com.google.android.material.R as M

/** La máxima de un lado: la moto inclinada justo esos grados, con el ángulo relleno de su color. */
class MotoInclinadaView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private var grados = 0f
    private var izquierda = false
    private val moto = DibujoMoto(context)
    private val gris = MaterialColors.getColor(this, M.attr.colorOnSurfaceVariant)
    private val oscuro = Ajustes.temaOscuro(context)
    private val angulo = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linea = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = gris
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val guiones = DashPathEffect(floatArrayOf(4f, 6f), 0f)
    private val circulo = RectF(-RADIO, -RADIO, RADIO, RADIO)

    /** [maxima], sin signo. Un 0 es que no se midió: la moto sale recta y apagada. */
    fun pintar(maxima: Double, aLaIzquierda: Boolean) {
        izquierda = aLaIzquierda
        grados = maxima.coerceIn(0.0, 90.0).toFloat()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val ancho = min(MeasureSpec.getSize(widthMeasureSpec), (ANCHO_MAXIMO_DP * resources.displayMetrics.density).toInt())
        setMeasuredDimension(ancho, (ancho * ALTO / ANCHO).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val sinMedir = grados == 0f
        // Se deja sitio hacia el lado al que cae; cuanto más recta, más al centro, para que quepa el otro manillar
        val aire = AIRE + (ANCHO / 2 - AIRE) * (1 - grados / CASI_RECTA).coerceAtLeast(0f)
        val pie = if (izquierda) ANCHO - aire else aire
        val escala = width / ANCHO
        canvas.save()
        canvas.scale(escala, escala)
        canvas.translate(pie, SUELO)

        if (!sinMedir) {
            angulo.color = ColorTumbada.colores(oscuro)[MapaRutaHelper.franja(grados.toDouble())]
            // Sobre el fondo oscuro se apaga mucho más: ahí va menos transparente
            angulo.alpha = if (oscuro) 100 else 56
            // En Android los ángulos se miden desde la derecha: -90 es la vertical
            canvas.drawArc(circulo, -90f, if (izquierda) -grados else grados, true, angulo)
        }
        linea.strokeWidth = 1.5f
        linea.pathEffect = guiones
        if (!sinMedir) canvas.drawLine(0f, 0f, 0f, -186f, linea)
        linea.strokeWidth = 2f
        linea.pathEffect = null
        canvas.drawLine(4 - pie, 1f, ANCHO - 4 - pie, 1f, linea)

        val capa = if (sinMedir) canvas.saveLayerAlpha(-pie, -SUELO, ANCHO - pie, ALTO - SUELO, 90) else canvas.save()
        canvas.rotate(if (izquierda) -grados else grados)
        moto.pintar(canvas)
        canvas.restoreToCount(capa)
        canvas.restore()
    }

    private companion object {
        // En unidades del dibujo
        const val ANCHO = 204f
        const val ALTO = 206f
        const val SUELO = 199f
        const val AIRE = 42f
        /** En grados: por debajo, el manillar del otro lado necesita más sitio. */
        const val CASI_RECTA = 20f
        const val RADIO = 180f
        const val ANCHO_MAXIMO_DP = 156
    }
}

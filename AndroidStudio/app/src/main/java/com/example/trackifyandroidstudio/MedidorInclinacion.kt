package com.example.trackifyandroidstudio

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import com.google.android.material.color.MaterialColors
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Medidor de aguja de la tumbada, como la cabina de la web (sin la moto): arco de −60° a +60°
 * con 0° arriba, aguja del color de la tumbada. [objetivo] es la tumbada con signo
 * (derecha positiva); la aguja se acerca a ella poco a poco en cada frame, así no da saltos
 * aunque los datos lleguen cada 200 ms (dispositivo) o cada 20 ms (móvil).
 */
class MedidorInclinacion @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    companion object {
        private const val ESCALA = 60.0
        private const val SUAVIZADO = 0.15
        private const val PARADA = 0.05
    }

    /** Grados con signo a los que va la aguja. */
    var objetivo: Double = 0.0
        set(valor) {
            field = if (valor.isFinite()) valor.coerceIn(-90.0, 90.0) else 0.0
            postInvalidateOnAnimation()
        }

    /** Grados que marca ahora la aguja. */
    private var mostrado = 0.0

    private val dp = resources.displayMetrics.density

    private val pintaPista = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 16 * dp
        color = MaterialColors.getColor(this@MedidorInclinacion, com.google.android.material.R.attr.colorSurfaceContainerHighest)
    }
    private val pintaArco = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 4 * dp
    }
    private val pintaAguja = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 4 * dp
    }
    private val pintaPunto = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pintaEje = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = MaterialColors.getColor(this@MedidorInclinacion, com.google.android.material.R.attr.colorOnSurface)
    }
    private val pintaReferencia = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1 * dp
        color = MaterialColors.getColor(this@MedidorInclinacion, com.google.android.material.R.attr.colorOutlineVariant)
    }
    private val pintaEtiqueta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12 * dp
        textAlign = Paint.Align.CENTER
        color = MaterialColors.getColor(this@MedidorInclinacion, com.google.android.material.R.attr.colorOnSurfaceVariant)
    }

    private val ovalo = RectF()
    private var centroX = 0f
    private var centroY = 0f
    private var radio = 0f

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // Proporción de la cabina de la web: el arco ocupa el ancho y la aguja sale de abajo
        val ancho = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(ancho, resolveSize((ancho * 0.62f).toInt(), heightMeasureSpec))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val margen = pintaPista.strokeWidth
        // Ancho del arco = 2·r·sin60°; alto desde el eje = r (arriba)
        radio = minOf((w - 2 * margen) / (2 * sin(Math.toRadians(ESCALA))).toFloat(), h - margen * 2.2f)
        centroX = w / 2f
        centroY = margen + radio
        ovalo.set(centroX - radio, centroY - radio, centroX + radio, centroY + radio)
        val inicio = centroX - radio * sin(Math.toRadians(ESCALA)).toFloat()
        val fin = centroX + radio * sin(Math.toRadians(ESCALA)).toFloat()
        // El degradado fijo de la web: rojo a los lados, verde arriba
        pintaArco.shader = LinearGradient(
            inicio, 0f, fin, 0f,
            intArrayOf(0xFFF87171.toInt(), 0xFFFB923C.toInt(), 0xFFFACC15.toInt(), 0xFF4ADE80.toInt(),
                0xFFFACC15.toInt(), 0xFFFB923C.toInt(), 0xFFF87171.toInt()),
            floatArrayOf(0f, .14f, .26f, .5f, .74f, .86f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // En el Canvas 0° es a la derecha y −90° arriba: el arco va de −150° a −30°
        val inicioArco = (-90 - ESCALA).toFloat()
        val barrido = (2 * ESCALA).toFloat()
        canvas.drawArc(ovalo, inicioArco, barrido, false, pintaPista)
        canvas.drawArc(ovalo, inicioArco, barrido, false, pintaArco)

        // Referencia de 0° (vertical)
        canvas.drawLine(centroX, centroY, centroX, centroY - radio + pintaPista.strokeWidth, pintaReferencia)

        // Etiquetas
        val bajoArco = centroY - radio * cos(Math.toRadians(ESCALA)).toFloat() + pintaEtiqueta.textSize * 1.8f
        canvas.drawText("60°", centroX - radio * sin(Math.toRadians(ESCALA)).toFloat(), bajoArco, pintaEtiqueta)
        canvas.drawText("60°", centroX + radio * sin(Math.toRadians(ESCALA)).toFloat(), bajoArco, pintaEtiqueta)
        canvas.drawText("0°", centroX, centroY - radio + pintaPista.strokeWidth + pintaEtiqueta.textSize * 1.4f, pintaEtiqueta)

        // Aguja: se acerca al objetivo un 15 % por frame
        val diferencia = objetivo - mostrado
        mostrado = if (abs(diferencia) < PARADA) objetivo else mostrado + diferencia * SUAVIZADO
        val angulo = Math.toRadians(mostrado.coerceIn(-ESCALA, ESCALA))
        val color = ColorTumbada.argb(mostrado)
        pintaAguja.color = color
        pintaPunto.color = color
        val puntaX = centroX + radio * sin(angulo).toFloat()
        val puntaY = centroY - radio * cos(angulo).toFloat()
        canvas.drawLine(centroX, centroY, puntaX, puntaY, pintaAguja)
        canvas.drawCircle(puntaX, puntaY, 7 * dp, pintaPunto)
        canvas.drawCircle(centroX, centroY, 6 * dp, pintaEje)

        if (mostrado != objetivo) postInvalidateOnAnimation()
    }
}

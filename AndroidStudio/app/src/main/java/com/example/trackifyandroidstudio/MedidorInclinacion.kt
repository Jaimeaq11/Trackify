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
 * con 0° arriba y una aguja corta del color de la tumbada que acaba en un punto sobre el arco
 * (el centro queda libre para el número). [objetivo] es la tumbada con signo
 * (derecha positiva); la aguja se acerca a ella poco a poco en cada frame, así no da saltos
 * aunque los datos lleguen cada 50 ms (dispositivo) o cada 20 ms (móvil). [alMoverse] avisa en
 * cada frame de lo que marca, para que el número de la pantalla siga a la aguja y no al dato en bruto.
 */
class MedidorInclinacion @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    companion object {
        private const val ESCALA = 60.0
        private const val SUAVIZADO = 0.15
        private const val PARADA = 0.05
        /** La aguja va desde aquí (fracción del radio) hasta el arco: deja el centro libre para el número. */
        private const val INICIO_AGUJA = 0.72f
    }

    /** Grados con signo a los que va la aguja. */
    var objetivo: Double = 0.0
        set(valor) {
            field = if (valor.isFinite()) valor.coerceIn(-90.0, 90.0) else 0.0
            postInvalidateOnAnimation()
        }

    /** Grados que marca ahora la aguja. */
    private var mostrado = 0.0

    /** Se llama en cada frame con los grados (con signo) que marca la aguja. */
    var alMoverse: ((Double) -> Unit)? = null

    private val oscuro = Ajustes.temaOscuro(context)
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

    /** Hueco arriba para la etiqueta "0°", encima del arco. */
    private val margenArriba get() = pintaPista.strokeWidth + pintaEtiqueta.textSize * 1.6f

    private fun radioPara(ancho: Int) =
        (ancho - 2 * pintaPista.strokeWidth) / (2 * sin(Math.toRadians(ESCALA))).toFloat()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // Solo la parte de arriba del círculo: del arco hasta sus extremos (r·cos60° = r/2) y las etiquetas
        val ancho = MeasureSpec.getSize(widthMeasureSpec)
        val alto = margenArriba + radioPara(ancho) * 0.5f + pintaEtiqueta.textSize * 2.2f
        setMeasuredDimension(ancho, resolveSize(alto.toInt(), heightMeasureSpec))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        radio = radioPara(w)
        centroX = w / 2f
        // El centro del círculo queda por debajo de la vista: solo se ve el arco
        centroY = margenArriba + radio
        ovalo.set(centroX - radio, centroY - radio, centroX + radio, centroY + radio)
        val inicio = centroX - radio * sin(Math.toRadians(ESCALA)).toFloat()
        val fin = centroX + radio * sin(Math.toRadians(ESCALA)).toFloat()
        // El degradado fijo de la web: rojo a los lados, verde arriba
        val (verde, amarillo, naranja, rojo) = ColorTumbada.colores(oscuro)
        pintaArco.shader = LinearGradient(
            inicio, 0f, fin, 0f,
            intArrayOf(rojo, naranja, amarillo, verde, amarillo, naranja, rojo),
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

        // Referencia de 0° (vertical, del tramo de la aguja)
        canvas.drawLine(centroX, centroY - radio * INICIO_AGUJA, centroX, centroY - radio + pintaPista.strokeWidth, pintaReferencia)

        // Etiquetas
        val bajoArco = centroY - radio * cos(Math.toRadians(ESCALA)).toFloat() + pintaEtiqueta.textSize * 1.8f
        canvas.drawText("60°", centroX - radio * sin(Math.toRadians(ESCALA)).toFloat(), bajoArco, pintaEtiqueta)
        canvas.drawText("60°", centroX + radio * sin(Math.toRadians(ESCALA)).toFloat(), bajoArco, pintaEtiqueta)
        canvas.drawText("0°", centroX, centroY - radio - pintaPista.strokeWidth * 0.9f, pintaEtiqueta)

        // Aguja: se acerca al objetivo un 15 % por frame
        val diferencia = objetivo - mostrado
        mostrado = if (abs(diferencia) < PARADA) objetivo else mostrado + diferencia * SUAVIZADO
        alMoverse?.invoke(mostrado)
        val angulo = Math.toRadians(mostrado.coerceIn(-ESCALA, ESCALA))
        val color = ColorTumbada.argb(mostrado, oscuro)
        pintaAguja.color = color
        pintaPunto.color = color
        val seno = sin(angulo).toFloat()
        val coseno = cos(angulo).toFloat()
        val puntaX = centroX + radio * seno
        val puntaY = centroY - radio * coseno
        canvas.drawLine(centroX + radio * INICIO_AGUJA * seno, centroY - radio * INICIO_AGUJA * coseno, puntaX, puntaY, pintaAguja)
        canvas.drawCircle(puntaX, puntaY, 7 * dp, pintaPunto)

        if (mostrado != objetivo) postInvalidateOnAnimation()
    }
}

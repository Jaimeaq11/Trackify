package com.example.trackifyandroidstudio

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import com.google.android.material.color.MaterialColors
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Medidor de la inclinación: medio círculo de −60° a +60° con el 0 arriba, que se rellena desde el
 * centro hacia el lado al que se tumba, con el color de la inclinación. Dentro queda libre para el
 * número. [objetivo] es la inclinación con signo (derecha positiva); el relleno se acerca a ella poco
 * a poco en cada frame, así no da saltos aunque los datos lleguen cada 50 ms (dispositivo) o cada
 * 20 ms (móvil). [alMoverse] avisa en cada frame de lo que marca, para que el número de la pantalla
 * siga al medidor y no al dato en bruto.
 */
class MedidorInclinacion @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    companion object {
        private const val ESCALA = 60.0
        /** Cada grado de inclinación ocupa 1,5 del arco: los 60° llegan a la horizontal. */
        private const val GRADOS_ARCO = 1.5
        private const val SUAVIZADO = 0.15
        private const val PARADA = 0.05
        /** Alto respecto al ancho: el medio círculo y el sitio del número y del lado. */
        private const val PROPORCION = 0.74f
    }

    /** Grados con signo a los que va el medidor. */
    var objetivo: Double = 0.0
        set(valor) {
            field = if (valor.isFinite()) valor.coerceIn(-90.0, 90.0) else 0.0
            postInvalidateOnAnimation()
        }

    /** Grados que marca ahora. */
    private var mostrado = 0.0

    private var maxIzquierda = 0.0
    private var maxDerecha = 0.0

    /** Marcas de la mayor inclinación de la ruta a cada lado (0 = sin marca). */
    fun marcarMaximas(izquierda: Double, derecha: Double) {
        if (izquierda == maxIzquierda && derecha == maxDerecha) return
        maxIzquierda = izquierda
        maxDerecha = derecha
        postInvalidateOnAnimation()
    }

    /** Sin medida (antes de salir, o demasiado despacio con el móvil): solo el arco y las marcas. */
    var apagado = false
        set(valor) {
            if (field == valor) return
            field = valor
            postInvalidateOnAnimation()
        }

    /** Se llama en cada frame con los grados (con signo) que marca. */
    var alMoverse: ((Double) -> Unit)? = null

    private val oscuro = Ajustes.temaOscuro(context)
    private val dp = resources.displayMetrics.density
    private val grosor = 14 * dp

    private fun trazo(ancho: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = ancho
    }

    private val pintaPista = trazo(grosor).apply {
        color = MaterialColors.getColor(this@MedidorInclinacion, com.google.android.material.R.attr.colorSurfaceContainerHighest)
    }
    private val pintaValor = trazo(grosor)
    private val pintaMarca = trazo(3 * dp).apply {
        color = MaterialColors.getColor(this@MedidorInclinacion, com.google.android.material.R.attr.colorOnSurface)
    }

    private val ovalo = RectF()
    private var centroX = 0f
    private var centroY = 0f
    private var radio = 0f

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val ancho = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(ancho, resolveSize((ancho * PROPORCION).toInt(), heightMeasureSpec))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        radio = w / 2f - grosor
        centroX = w / 2f
        centroY = radio + grosor
        ovalo.set(centroX - radio, centroY - radio, centroX + radio, centroY + radio)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        // En el Canvas 0° es a la derecha y −90° arriba
        canvas.drawArc(ovalo, -180f, 180f, false, pintaPista)

        val diferencia = objetivo - mostrado
        mostrado = if (abs(diferencia) < PARADA) objetivo else mostrado + diferencia * SUAVIZADO
        alMoverse?.invoke(mostrado)

        pintaValor.color = ColorTumbada.argb(mostrado, oscuro)
        val barrido = (mostrado.coerceIn(-ESCALA, ESCALA) * GRADOS_ARCO).toFloat()
        // Recto: un punto arriba (un arco de 0° no se pinta en todos los móviles)
        if (apagado) { /* sin relleno ni punto */ }
        else if (abs(barrido) < 0.5f) canvas.drawPoint(centroX, centroY - radio, pintaValor)
        else canvas.drawArc(ovalo, -90f, barrido, false, pintaValor)

        if (maxIzquierda >= 1) marca(canvas, -maxIzquierda)
        if (maxDerecha >= 1) marca(canvas, maxDerecha)

        if (mostrado != objetivo) postInvalidateOnAnimation()
    }

    /** Raya corta por dentro del arco. */
    private fun marca(canvas: Canvas, grados: Double) {
        val angulo = Math.toRadians(grados.coerceIn(-ESCALA, ESCALA) * GRADOS_ARCO)
        val seno = sin(angulo).toFloat()
        val coseno = cos(angulo).toFloat()
        val fuera = radio - grosor / 2 - 4 * dp
        val dentro = fuera - 12 * dp
        canvas.drawLine(
            centroX + fuera * seno, centroY - fuera * coseno,
            centroX + dentro * seno, centroY - dentro * coseno, pintaMarca
        )
    }
}

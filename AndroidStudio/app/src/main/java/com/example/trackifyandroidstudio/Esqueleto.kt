package com.example.trackifyandroidstudio

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import androidx.core.content.ContextCompat

/**
 * La silueta de una pantalla mientras cargan sus datos: dentro van tarjetas normales con un [Bloque] donde irá cada dato,
 * y un brillo los recorre todos de izquierda a derecha. Guarda su sitio desde el principio, pero solo se ve si la carga tarda.
 * Con las animaciones de Android quitadas, no hay brillo.
 */
class Esqueleto @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {

    private val bloques = mutableListOf<Bloque>()

    /** Por dónde va el brillo, en píxeles desde la izquierda. */
    var brillo = Float.NEGATIVE_INFINITY
        private set

    val anchoBrillo get() = width * 0.6f

    private val barrido = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1400L
        interpolator = LinearInterpolator()
        repeatCount = ValueAnimator.INFINITE
        addUpdateListener {
            brillo = -anchoBrillo + (width + anchoBrillo) * it.animatedValue as Float
            bloques.forEach(View::invalidate)
        }
    }

    init {
        contentDescription = "Cargando"
    }

    fun mostrar() {
        visibility = VISIBLE
        alpha = 0f
        animate().alpha(1f).setStartDelay(ESPERA_MS).setDuration(200L).start()
    }

    fun ocultar() {
        animate().cancel()
        visibility = GONE
    }

    fun apuntar(bloque: Bloque) {
        bloques += bloque
    }

    fun quitar(bloque: Bloque) {
        bloques -= bloque
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible) barrido.start() else barrido.cancel()
    }

    override fun onDetachedFromWindow() {
        barrido.cancel()
        super.onDetachedFromWindow()
    }

    private companion object {
        /** Si carga antes, no llega a verse: sería un parpadeo. */
        const val ESPERA_MS = 250L
    }
}

/** El hueco de un dato dentro de un [Esqueleto]. */
class Bloque @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    private val esquina: Float
    private var esqueleto: Esqueleto? = null
    private val fondo = ContextCompat.getColor(context, R.color.esqueleto)
    private val claro = ContextCompat.getColor(context, R.color.esqueleto_brillo)
    private val pinta = Paint(Paint.ANTI_ALIAS_FLAG)
    private val matriz = Matrix()
    private val sitio = Rect()

    init {
        val atributos = context.obtainStyledAttributes(attrs, R.styleable.Bloque)
        esquina = atributos.getDimension(R.styleable.Bloque_esquina, 6 * resources.displayMetrics.density)
        atributos.recycle()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        esqueleto = generateSequence(parent) { it.parent }.filterIsInstance<Esqueleto>().firstOrNull()?.also { it.apuntar(this) }
    }

    override fun onDetachedFromWindow() {
        esqueleto?.quitar(this)
        esqueleto = null
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val todo = esqueleto ?: return
        if (pinta.shader == null && todo.width > 0) {
            pinta.shader = LinearGradient(0f, 0f, todo.anchoBrillo, 0f, intArrayOf(fondo, claro, fondo), null, Shader.TileMode.CLAMP)
        }
        // El brillo es uno solo para toda la silueta: cada hueco enseña la parte que le toca
        sitio.set(0, 0, width, height)
        todo.offsetDescendantRectToMyCoords(this, sitio)
        matriz.setTranslate(todo.brillo.coerceAtLeast(-todo.anchoBrillo) - sitio.left, 0f)
        pinta.shader?.setLocalMatrix(matriz)
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), esquina, esquina, pinta)
    }
}

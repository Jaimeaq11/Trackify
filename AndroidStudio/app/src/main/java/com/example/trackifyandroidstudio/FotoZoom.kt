package com.example.trackifyandroidstudio

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.appcompat.widget.AppCompatImageView
import kotlin.math.abs
import kotlin.math.max

/**
 * Foto que cabe entera en la pantalla y se amplía con dos dedos o con doble toque.
 * Sin ampliar, deslizar de lado pasa a la siguiente (lo lleva el ViewPager2 que la contiene);
 * ampliada, la mueve, y al llegar al borde también deja pasar.
 */
class FotoZoom @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    AppCompatImageView(context, attrs) {

    private var zoom = 1f
    private var moverX = 0f
    private var moverY = 0f
    private val encajada = Matrix()
    private val matriz = Matrix()
    private val marco = RectF()

    private val gestos = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true

        override fun onSingleTapConfirmed(e: MotionEvent) = performClick()

        override fun onDoubleTap(e: MotionEvent): Boolean {
            ampliar(if (zoom > 1f) 1f else ZOOM_DOBLE_TOQUE, e.x, e.y)
            return true
        }

        override fun onScroll(inicio: MotionEvent?, e: MotionEvent, dx: Float, dy: Float): Boolean {
            if (zoom == 1f) return false
            val antes = moverX
            moverX -= dx
            moverY -= dy
            aplicar()
            if (moverX == antes && abs(dx) > abs(dy) && e.pointerCount == 1) reservarGesto(false)
            return true
        }
    })

    private val pellizco = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            ampliar(zoom * d.scaleFactor, d.focusX, d.focusY)
            return true
        }
    })

    init {
        scaleType = ScaleType.MATRIX
    }

    override fun setImageDrawable(drawable: Drawable?) {
        super.setImageDrawable(drawable)
        encajar()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        encajar()
    }

    @SuppressLint("ClickableViewAccessibility") // el toque simple llama a performClick()
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN || event.pointerCount > 1) {
            reservarGesto(zoom > 1f || event.pointerCount > 1)
        }
        pellizco.onTouchEvent(event)
        gestos.onTouchEvent(event)
        return true
    }

    /** true para que el ViewPager2 no se quede con el gesto. */
    private fun reservarGesto(reservar: Boolean) = parent.requestDisallowInterceptTouchEvent(reservar)

    private fun encajar() {
        val foto = drawable ?: return
        if (width == 0 || height == 0) return
        marco.set(0f, 0f, foto.intrinsicWidth.toFloat(), foto.intrinsicHeight.toFloat())
        encajada.setRectToRect(marco, RectF(0f, 0f, width.toFloat(), height.toFloat()), Matrix.ScaleToFit.CENTER)
        zoom = 1f
        aplicar()
    }

    /** Amplía dejando quieto el punto (x, y) que se está tocando. */
    private fun ampliar(nuevo: Float, x: Float, y: Float) {
        val limitado = nuevo.coerceIn(1f, ZOOM_MAXIMO)
        val cambio = limitado / zoom
        moverX = (x - width / 2f) * (1 - cambio) + moverX * cambio
        moverY = (y - height / 2f) * (1 - cambio) + moverY * cambio
        zoom = limitado
        aplicar()
    }

    private fun aplicar() {
        val foto = drawable ?: return
        marco.set(0f, 0f, foto.intrinsicWidth.toFloat(), foto.intrinsicHeight.toFloat())
        encajada.mapRect(marco)
        // La foto no se puede sacar de la pantalla; si cabe entera, se queda centrada
        val topeX = max(0f, (marco.width() * zoom - width) / 2)
        val topeY = max(0f, (marco.height() * zoom - height) / 2)
        moverX = moverX.coerceIn(-topeX, topeX)
        moverY = moverY.coerceIn(-topeY, topeY)
        matriz.set(encajada)
        matriz.postScale(zoom, zoom, width / 2f, height / 2f)
        matriz.postTranslate(moverX, moverY)
        imageMatrix = matriz
    }

    private companion object {
        const val ZOOM_MAXIMO = 5f
        const val ZOOM_DOBLE_TOQUE = 2.5f
    }
}

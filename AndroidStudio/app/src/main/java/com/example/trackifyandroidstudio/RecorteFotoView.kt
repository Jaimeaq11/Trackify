package com.example.trackifyandroidstudio

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View

/** Foto que se mueve y se amplía por debajo de un círculo fijo. Las cuentas están en [EncuadreFoto]. */
class RecorteFotoView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    View(context, attrs) {

    private var foto: Bitmap? = null
    var encuadre: EncuadreFoto? = null
        private set

    private val matriz = Matrix()
    private val fuera = Path()
    private val pincelFoto = Paint(Paint.FILTER_BITMAP_FLAG)
    private val pincelFuera = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(160, 0, 0, 0) }
    private val pincelBorde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2 * resources.displayMetrics.density
    }
    private val margen = 24 * resources.displayMetrics.density
    private val radio get() = ((minOf(width, height) / 2f) - margen).coerceAtLeast(1f)

    private val gestos = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent) = true

        override fun onScroll(inicio: MotionEvent?, e: MotionEvent, dx: Float, dy: Float): Boolean {
            cambiar { mover(-dx, -dy) }
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            cambiar {
                val nuevo = if (zoom > 1f) 1f else EncuadreFoto.ZOOM_DOBLE_TOQUE
                ampliar(nuevo, e.x - width / 2f, e.y - height / 2f)
            }
            return true
        }
    })

    private val pellizco = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(d: ScaleGestureDetector): Boolean {
            cambiar { ampliar(zoom * d.scaleFactor, d.focusX - width / 2f, d.focusY - height / 2f) }
            return true
        }
    })

    fun ponerFoto(bitmap: Bitmap) {
        foto = bitmap
        encuadre = EncuadreFoto(bitmap.width, bitmap.height).apply { diametro = radio * 2 }
        invalidate()
    }

    /** Gira la foto 90° a la derecha. */
    fun girar() {
        val actual = foto ?: return
        foto = Bitmap.createBitmap(actual, 0, 0, actual.width, actual.height, Matrix().apply { postRotate(90f) }, true)
        cambiar { girar() }
    }

    /** Lo que queda dentro del círculo, en un cuadrado de [tamanio] píxeles (la app ya lo pinta redondo). */
    fun recortar(tamanio: Int): Bitmap? {
        val original = foto ?: return null
        val e = encuadre ?: return null
        val origen = Rect(
            e.izquierda.toInt(), e.arriba.toInt(), (e.izquierda + e.lado).toInt(), (e.arriba + e.lado).toInt()
        )
        val recorte = Bitmap.createBitmap(tamanio, tamanio, Bitmap.Config.ARGB_8888)
        Canvas(recorte).drawBitmap(original, origen, RectF(0f, 0f, tamanio.toFloat(), tamanio.toFloat()), pincelFoto)
        return recorte
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        encuadre?.diametro = radio * 2
        fuera.reset()
        fuera.fillType = Path.FillType.EVEN_ODD
        fuera.addRect(0f, 0f, w.toFloat(), h.toFloat(), Path.Direction.CW)
        fuera.addCircle(w / 2f, h / 2f, radio, Path.Direction.CW)
    }

    override fun onDraw(canvas: Canvas) {
        val imagen = foto ?: return
        val e = encuadre ?: return
        matriz.setTranslate(-e.centroX, -e.centroY)
        matriz.postScale(e.escala, e.escala)
        matriz.postTranslate(width / 2f, height / 2f)
        canvas.drawBitmap(imagen, matriz, pincelFoto)
        canvas.drawPath(fuera, pincelFuera)
        canvas.drawCircle(width / 2f, height / 2f, radio, pincelBorde)
    }

    @SuppressLint("ClickableViewAccessibility") // no hay toque simple: solo mover y ampliar
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (foto == null) return false
        pellizco.onTouchEvent(event)
        gestos.onTouchEvent(event)
        return true
    }

    private fun cambiar(cambio: EncuadreFoto.() -> Unit) {
        encuadre?.cambio()
        invalidate()
    }
}

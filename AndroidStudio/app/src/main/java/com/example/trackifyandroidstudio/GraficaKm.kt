package com.example.trackifyandroidstudio

import androidx.core.content.ContextCompat
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.view.animation.DecelerateInterpolator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.res.ResourcesCompat
import com.google.android.material.color.MaterialColors
import kotlin.math.min
import com.google.android.material.R as M

/** Salto entre las líneas del eje: un número redondo tal que con tres se llegue a [maximo]. */
fun pasoEje(maximo: Double): Double {
    val tercio = max(maximo, 3.0) / 3
    val decena = 10.0.pow(floor(log10(tercio)))
    return listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * decena }.first { it >= tercio - 1e-9 }
}

/** Barras con los km de cada mes o día. Al tocar una se marca y se avisa por [alElegir] para escribir su valor. */
class GraficaKm @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    var alElegir: ((BarraKm) -> Unit)? = null

    private var barras: List<BarraKm> = emptyList()
    private var elegida = 0
    private var tope = 1.0

    private val dp = resources.displayMetrics.density
    private val sp = dp * resources.configuration.fontScale
    private val colorBarra = MaterialColors.getColor(this, M.attr.colorPrimary)
    private val colorApagado = ContextCompat.getColor(context, R.color.barra_km)
    private val pintaRejilla = Paint().apply {
        strokeWidth = resources.displayMetrics.density
        color = MaterialColors.getColor(this@GraficaKm, M.attr.colorOutlineVariant)
    }
    private val pintaBarra = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pintaTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12 * sp
        typeface = ResourcesCompat.getFont(context, R.font.figtree)
        color = MaterialColors.getColor(this@GraficaKm, M.attr.colorOnSurfaceVariant)
    }
    private val forma = Path()
    private var altura = 1f // de 0 a 1 mientras las barras crecen

    fun crecer() {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 450L
            startDelay = 120L
            interpolator = DecelerateInterpolator(2f)
            addUpdateListener {
                altura = it.animatedValue as Float
                invalidate()
            }
            altura = 0f
            start()
        }
    }

    /** Empieza marcada la barra más alta (si empatan, la última). */
    fun pintar(nuevas: List<BarraKm>) {
        barras = nuevas
        tope = pasoEje(nuevas.maxOfOrNull { it.km } ?: 0.0) * 3
        elegir(nuevas.indices.maxWithOrNull(compareBy({ nuevas[it].km }, { it })) ?: return)
    }

    private fun elegir(i: Int) {
        elegida = i
        val barra = barras[i]
        contentDescription = "Gráfica de kilómetros. ${barra.nombre}: ${Formato.distancia(barra.km)}"
        alElegir?.invoke(barra)
        invalidate()
    }

    private val altoEtiquetas get() = pintaTexto.textSize * 1.8f
    private val margenEje get() = pintaTexto.measureText(marca(tope)) + 8 * dp
    private val anchoHueco get() = (width - margenEje) / barras.size

    private fun marca(km: Double) = "${Formato.numero(km)} km"

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (barras.isEmpty()) return
        val suelo = height - altoEtiquetas
        val techo = pintaTexto.textSize / 2

        pintaTexto.textAlign = Paint.Align.LEFT
        for (i in 0..3) {
            val y = suelo - (suelo - techo) * i / 3
            canvas.drawLine(margenEje, y, width.toFloat(), y, pintaRejilla)
            canvas.drawText(marca(tope * i / 3), 0f, y + pintaTexto.textSize * 0.35f, pintaTexto)
        }
        pintaTexto.textAlign = Paint.Align.CENTER
        val ancho = min(anchoHueco - 3 * dp, 22 * dp)
        // Si los nombres no caben todos (letra grande), se escribe uno de cada dos, contando desde el último
        val anchoEtiqueta = barras.maxOf { pintaTexto.measureText(it.etiqueta) }
        val salto = if (anchoEtiqueta + 2 * dp > anchoHueco && barras.all { it.etiqueta.isNotEmpty() }) 2 else 1
        barras.forEachIndexed { i, barra ->
            val centro = margenEje + anchoHueco * (i + 0.5f)
            if (barra.km > 0) {
                val alto = ((suelo - techo) * barra.km / tope).toFloat().coerceAtLeast(2 * dp) * altura
                val r = min(4 * dp, min(ancho / 2, alto))
                forma.reset() // redondeada solo por arriba
                forma.addRoundRect(
                    centro - ancho / 2, suelo - alto, centro + ancho / 2, suelo,
                    floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f), Path.Direction.CW
                )
                pintaBarra.color = if (i == elegida) colorBarra else colorApagado
                canvas.drawPath(forma, pintaBarra)
            }
            if ((barras.lastIndex - i) % salto == 0) canvas.drawText(barra.etiqueta, centro, height - pintaTexto.textSize * 0.3f, pintaTexto)
        }
    }

    // Vale tocar en toda la columna, no solo en la barra
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP && barras.isNotEmpty()) {
            elegir(((event.x - margenEje) / anchoHueco).toInt().coerceIn(barras.indices))
        }
        return true
    }
}

package com.example.trackifyandroidstudio

import android.annotation.SuppressLint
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

/** Barras con los km de cada mes o día. Al tocar una se marca y se avisa por [alElegir] para escribir su valor. */
class GraficaKm @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    var alElegir: ((BarraKm) -> Unit)? = null

    private var barras: List<BarraKm> = emptyList()
    private var elegida = 0
    private var tope = 1.0

    private val dp = resources.displayMetrics.density
    private val sp = dp * resources.configuration.fontScale
    private val colorBarra = MaterialColors.getColor(this, M.attr.colorPrimary)
    private val colorApagado =
        MaterialColors.layer(MaterialColors.getColor(this, M.attr.colorSurface), colorBarra, 0.22f)
    private val pintaBarra = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pintaTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12 * sp
        typeface = ResourcesCompat.getFont(context, R.font.figtree)
        color = MaterialColors.getColor(this@GraficaKm, M.attr.colorOnSurfaceVariant)
    }
    private val forma = Path()

    /** Empieza marcada la barra más alta (si empatan, la última). */
    fun pintar(nuevas: List<BarraKm>) {
        barras = nuevas
        tope = nuevas.maxOfOrNull { it.km }?.takeIf { it > 0 } ?: 1.0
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
    private val anchoHueco get() = width.toFloat() / barras.size

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (barras.isEmpty()) return
        val suelo = height - altoEtiquetas

        pintaTexto.textAlign = Paint.Align.CENTER
        val ancho = min(anchoHueco - 3 * dp, 22 * dp)
        barras.forEachIndexed { i, barra ->
            val centro = anchoHueco * (i + 0.5f)
            if (barra.km > 0) {
                val alto = (suelo * barra.km / tope).toFloat().coerceAtLeast(2 * dp)
                val r = min(4 * dp, min(ancho / 2, alto))
                forma.reset() // redondeada solo por arriba
                forma.addRoundRect(
                    centro - ancho / 2, suelo - alto, centro + ancho / 2, suelo,
                    floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f), Path.Direction.CW
                )
                pintaBarra.color = if (i == elegida) colorBarra else colorApagado
                canvas.drawPath(forma, pintaBarra)
            }
            canvas.drawText(barra.etiqueta, centro, height - pintaTexto.textSize * 0.3f, pintaTexto)
        }
    }

    // Vale tocar en toda la columna, no solo en la barra
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP && barras.isNotEmpty()) {
            elegir((event.x / anchoHueco).toInt().coerceIn(barras.indices))
        }
        return true
    }
}

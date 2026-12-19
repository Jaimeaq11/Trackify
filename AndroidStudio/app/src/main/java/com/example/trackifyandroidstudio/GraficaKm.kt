package com.example.trackifyandroidstudio

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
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
    // Opaco: con transparencia se vería la línea del eje por detrás
    private val colorApagado =
        MaterialColors.layer(MaterialColors.getColor(this, M.attr.colorSurfaceContainer), colorBarra, 0.45f)
    private val pintaBarra = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pintaLinea = Paint().apply {
        strokeWidth = dp
        color = MaterialColors.getColor(this@GraficaKm, M.attr.colorOutlineVariant)
    }
    private val pintaTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 11 * sp
        color = MaterialColors.getColor(this@GraficaKm, M.attr.colorOnSurfaceVariant)
    }
    private val forma = Path()

    /** Empieza marcada la barra más alta (si empatan, la última). */
    fun pintar(nuevas: List<BarraKm>) {
        barras = nuevas
        tope = topeEje(nuevas.maxOfOrNull { it.km } ?: 0.0)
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
    private val anchoEje get() = pintaTexto.measureText(Formato.numero(tope)) + 8 * dp
    private val anchoHueco get() = (width - anchoEje) / barras.size

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (barras.isEmpty()) return
        val arriba = pintaTexto.textSize
        val suelo = height - altoEtiquetas
        val finBarras = width - anchoEje

        // Eje a la derecha: 0, la mitad y el tope
        pintaTexto.textAlign = Paint.Align.RIGHT
        for (valor in listOf(0.0, tope / 2, tope)) {
            val y = suelo - ((suelo - arriba) * valor / tope).toFloat()
            canvas.drawLine(0f, y, finBarras, y, pintaLinea)
            canvas.drawText(Formato.numero(valor), width.toFloat(), y + pintaTexto.textSize * 0.35f, pintaTexto)
        }

        pintaTexto.textAlign = Paint.Align.CENTER
        val ancho = min(anchoHueco - 2 * dp, 20 * dp)
        barras.forEachIndexed { i, barra ->
            val centro = anchoHueco * (i + 0.5f)
            if (barra.km > 0) {
                val alto = ((suelo - arriba) * barra.km / tope).toFloat().coerceAtLeast(2 * dp)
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

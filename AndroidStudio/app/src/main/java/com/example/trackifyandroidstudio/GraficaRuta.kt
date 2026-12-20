package com.example.trackifyandroidstudio

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.google.android.material.color.MaterialColors
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import com.google.android.material.R as M

/** Un punto de la ruta y a qué distancia de la salida está. */
class PuntoKm(val km: Double, val punto: PuntoResponse)

/** Lo más alto de un tramo, que se pinta como una barra. Sin [izquierda], todo va hacia arriba. */
class BarraRuta(val derecha: PuntoKm?, val izquierda: PuntoKm?, val velocidad: PuntoKm) {
    val inclinacion: PuntoKm get() = listOfNotNull(derecha, izquierda).maxBy { it.punto.inclinacion }
}

/** Los puntos con su distancia; vacío si la ruta no se mueve del sitio. */
fun recorridoDe(puntos: List<PuntoResponse>): List<PuntoKm> {
    if (puntos.size < 2) return emptyList()
    var km = 0.0
    val recorrido = puntos.mapIndexed { i, b ->
        if (i > 0) {
            val a = puntos[i - 1]
            val norte = (b.latitud - a.latitud) * 111.2
            val este = (b.longitud - a.longitud) * 111.2 * cos(Math.toRadians(a.latitud))
            km += hypot(norte, este)
        }
        PuntoKm(km, b)
    }
    return if (km > 0) recorrido else emptyList()
}

/**
 * Parte de [desde] a [hasta] (km) en [cuantas] tramos iguales, cada uno con su máximo a cada lado: con un
 * pico por curva, una ruta larga no hay quien la lea. Las rutas antiguas no guardan el lado: van a la derecha.
 */
fun barrasDe(recorrido: List<PuntoKm>, desde: Double, hasta: Double, cuantas: Int): List<BarraRuta> {
    var i = recorrido.indexOfFirst { it.km >= desde }.coerceAtLeast(0)
    return List(cuantas) { n ->
        val fin = desde + (hasta - desde) * (n + 1) / cuantas
        val tramo = mutableListOf<PuntoKm>()
        while (i < recorrido.size && recorrido[i].km < fin) tramo += recorrido[i++]
        // Sin puntos en el tramo vale el siguiente, que mide lo que ha pasado desde el anterior
        if (tramo.isEmpty() || n == cuantas - 1 && i == recorrido.lastIndex) tramo += recorrido[min(i, recorrido.lastIndex)]
        val (izquierda, derecha) = tramo.partition { it.punto.lado == "IZQUIERDA" }
        BarraRuta(
            derecha = derecha.maxByOrNull { it.punto.inclinacion },
            izquierda = izquierda.maxByOrNull { it.punto.inclinacion },
            velocidad = tramo.maxBy { it.punto.velocidad }
        )
    }
}

/**
 * Inclinación o velocidad a lo largo de la ruta, en barras con el máximo de cada tramo. La inclinación,
 * derecha hacia arriba e izquierda hacia abajo. Con dos dedos (o doble toque) se amplía, y al pasar uno
 * se marca la barra y se avisa por [alElegir] para señalarla en el mapa.
 */
class GraficaRuta @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    enum class Dato { INCLINACION, VELOCIDAD }

    var alElegir: ((PuntoResponse) -> Unit)? = null

    private var recorrido: List<PuntoKm> = emptyList()
    private var barras: List<BarraRuta> = emptyList()
    private var conLado = false
    private var dato = Dato.INCLINACION
    private var elegida: Int? = null

    // Lo que se ve, en km
    private var desde = 0.0
    private var ancho = 0.0
    private val total get() = recorrido.last().km

    private val dp = resources.displayMetrics.density
    private val sp = dp * resources.configuration.fontScale
    private val colorTexto = MaterialColors.getColor(this, M.attr.colorOnSurface)
    private val colorAcento = ContextCompat.getColor(context, R.color.acento_mapa)
    private val relleno = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linea = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = dp
        color = MaterialColors.getColor(this@GraficaRuta, M.attr.colorOutline)
    }
    private val textoEje = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12 * sp
        typeface = ResourcesCompat.getFont(context, R.font.figtree)
        color = MaterialColors.getColor(this@GraficaRuta, M.attr.colorOnSurfaceVariant)
    }
    private val textoValor = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 15 * sp
        color = colorAcento
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(ResourcesCompat.getFont(context, R.font.figtree), Typeface.BOLD)
    }

    fun pintar(nuevo: List<PuntoKm>) {
        recorrido = nuevo
        conLado = nuevo.any { it.punto.lado == "IZQUIERDA" }
        if (nuevo.isEmpty()) barras = emptyList() else ver(0.0, total)
        describir()
    }

    fun mostrar(nuevo: Dato) {
        dato = nuevo
        describir()
        invalidate()
    }

    /** Enseña [nuevoAncho] km a partir de [nuevoDesde], sin salirse de la ruta ni ampliar más que los datos. */
    private fun ver(nuevoDesde: Double, nuevoAncho: Double) {
        val minimo = max(1.0, total * BARRAS / recorrido.size).coerceAtMost(total)
        ancho = nuevoAncho.coerceIn(minimo, total)
        desde = nuevoDesde.coerceIn(0.0, total - ancho)
        barras = barrasDe(recorrido, desde, desde + ancho, min(BARRAS, recorrido.size))
        elegida = null
        invalidate()
    }

    private fun punto(b: BarraRuta) = if (dato == Dato.INCLINACION) b.inclinacion else b.velocidad
    private fun valor(p: PuntoKm) = if (dato == Dato.INCLINACION) p.punto.inclinacion else p.punto.velocidad

    private fun textoDe(p: PuntoKm): String = when {
        dato == Dato.VELOCIDAD -> Formato.velocidad(p.punto.velocidad)
        !conLado || p.punto.inclinacion < 1 -> Formato.gradosEnteros(p.punto.inclinacion)
        p.punto.lado == "IZQUIERDA" -> "${Formato.gradosEnteros(p.punto.inclinacion)} izquierda"
        else -> "${Formato.gradosEnteros(p.punto.inclinacion)} derecha"
    }

    private fun describir() {
        val mayor = recorrido.maxByOrNull(::valor) ?: return
        val nombre = if (dato == Dato.INCLINACION) "inclinación" else "velocidad"
        contentDescription = "Gráfica de $nombre. Máxima: ${textoDe(mayor)}, en el kilómetro ${Formato.numero(mayor.km)}"
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (barras.isEmpty()) return
        val arriba = textoValor.textSize * 1.8f // sitio para el valor elegido
        val abajo = height - textoEje.textSize * 1.8f
        // El tope es el de toda la ruta: al ampliar, las barras no cambian de escala
        val tope = max(recorrido.maxOf(::valor), if (dato == Dato.INCLINACION) 30.0 else 50.0)
        val cero = if (dato == Dato.INCLINACION && conLado) (arriba + abajo) / 2 else abajo
        fun alto(p: PuntoKm) = (valor(p) / tope * (cero - arriba)).toFloat()

        val paso = width.toFloat() / barras.size
        barras.forEachIndexed { i, b ->
            val izquierda = i * paso + paso * 0.14f
            val derecha = (i + 1) * paso - paso * 0.14f
            val apagada = elegida != null && elegida != i
            if (dato == Dato.VELOCIDAD) {
                barra(canvas, izquierda, derecha, cero, -alto(b.velocidad), colorTexto, apagada)
            } else {
                b.derecha?.let { barra(canvas, izquierda, derecha, cero, -alto(it), colorTumbada(it), apagada) }
                b.izquierda?.let { barra(canvas, izquierda, derecha, cero, alto(it), colorTumbada(it), apagada) }
            }
        }
        canvas.drawLine(0f, cero, width.toFloat(), cero, linea)

        val yEje = height - textoEje.textSize * 0.4f
        textoEje.textAlign = Paint.Align.LEFT
        canvas.drawText(if (desde == 0.0) "0 km" else Formato.distancia(desde), 0f, yEje, textoEje)
        textoEje.textAlign = Paint.Align.CENTER
        canvas.drawText(Formato.distancia(desde + ancho / 2), width / 2f, yEje, textoEje)
        textoEje.textAlign = Paint.Align.RIGHT
        canvas.drawText(Formato.distancia(desde + ancho), width.toFloat(), yEje, textoEje)

        val marcada = elegida
        if (marcada != null) {
            val p = punto(barras[marcada])
            val texto = "${textoDe(p)} · km ${Formato.numero(p.km)}"
            val mitad = textoValor.measureText(texto) / 2
            canvas.drawText(
                texto, ((marcada + 0.5f) * paso).coerceIn(mitad, max(mitad, width - mitad)), textoValor.textSize, textoValor
            )
        } else if (ancho == total) {
            textoEje.textAlign = Paint.Align.LEFT
            canvas.drawText("Máximo de cada tramo. Amplía con dos dedos", 0f, textoValor.textSize, textoEje)
        }
    }

    private fun colorTumbada(p: PuntoKm) =
        ContextCompat.getColor(context, MapaRutaHelper.colorPorTumbada(p.punto.inclinacion))

    private fun barra(canvas: Canvas, izquierda: Float, derecha: Float, cero: Float, alto: Float, color: Int, apagada: Boolean) {
        relleno.color = color
        if (apagada) relleno.alpha = 90
        val radio = min((derecha - izquierda) / 2, abs(alto))
        canvas.save()
        // Redonda solo por fuera: en la línea del cero termina recta
        canvas.clipRect(izquierda, min(cero, cero + alto), derecha, max(cero, cero + alto))
        val dentro = if (alto < 0) radio else -radio
        canvas.drawRoundRect(izquierda, min(cero + dentro, cero + alto), derecha, max(cero + dentro, cero + alto), radio, radio, relleno)
        canvas.restore()
    }

    // Un dedo en horizontal es de la gráfica; en vertical, de la pantalla (si no, no se podría bajar)
    private var xInicial = 0f
    private var yInicial = 0f
    private var pellizco: Pellizco? = null
    private var huboPellizco = false

    /** Cómo estaba la gráfica al apoyar el segundo dedo: [km] es lo que había entre los dos. */
    private class Pellizco(val km: Double, val ancho: Double, val separacion: Float)

    private fun centro(e: MotionEvent) = (e.getX(0) + e.getX(1)) / 2
    private fun separacion(e: MotionEvent) = max(hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1)), dp)

    private val dobleToque = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (ancho < total) ver(0.0, total) else {
                val km = desde + e.x / width * ancho
                ver(km - total / 8, total / 4)
            }
            huboPellizco = true // al levantar el dedo no se elige nada
            return true
        }
    })

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (barras.isEmpty()) return false
        if (event.actionMasked == MotionEvent.ACTION_DOWN) huboPellizco = false
        dobleToque.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                xInicial = event.x
                yInicial = event.y
            }
            MotionEvent.ACTION_POINTER_DOWN -> if (event.pointerCount == 2) {
                parent.requestDisallowInterceptTouchEvent(true)
                pellizco = Pellizco(desde + centro(event) / width * ancho, ancho, separacion(event))
                huboPellizco = true
            }
            MotionEvent.ACTION_MOVE -> {
                val inicio = pellizco
                val horizontal = abs(event.x - xInicial)
                if (inicio != null && event.pointerCount >= 2) {
                    val nuevoAncho = (inicio.ancho * inicio.separacion / separacion(event)).coerceAtMost(total)
                    ver(inicio.km - centro(event) / width * nuevoAncho, nuevoAncho)
                } else if (!huboPellizco && horizontal > 4 * dp && horizontal > abs(event.y - yInicial)) {
                    parent.requestDisallowInterceptTouchEvent(true)
                    elegir(event.x)
                }
            }
            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> pellizco = null
            MotionEvent.ACTION_UP -> {
                pellizco = null
                if (!huboPellizco) elegir(event.x)
            }
        }
        return true
    }

    private fun elegir(x: Float) {
        val nueva = (x / width * barras.size).toInt().coerceIn(barras.indices)
        if (nueva == elegida) return
        elegida = nueva
        alElegir?.invoke(punto(barras[nueva]).punto)
        invalidate()
    }

    private companion object {
        const val BARRAS = 40
    }
}

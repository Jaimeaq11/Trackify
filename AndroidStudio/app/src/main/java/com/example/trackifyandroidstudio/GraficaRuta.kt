package com.example.trackifyandroidstudio

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.ColorUtils
import com.google.android.material.color.MaterialColors
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import com.google.android.material.R as M

/** Un punto de la ruta y a qué distancia de la salida está. Con [corte], no se une con el anterior. */
class PuntoKm(val km: Double, val punto: PuntoResponse, val corte: Boolean = false)

/** Los puntos con su distancia, que no suma parado ni en los cortes; vacío si la ruta no se mueve del sitio. */
fun recorridoDe(puntos: List<PuntoResponse>): List<PuntoKm> {
    var km = 0.0
    val recorrido = mutableListOf<PuntoKm>()
    tramosDe(puntos).forEach { tramo ->
        tramo.forEachIndexed { i, b ->
            if (i > 0) {
                val a = tramo[i - 1]
                val parado = a.velocidad < GrabacionRuta.VELOCIDAD_MIN_KMH && b.velocidad < GrabacionRuta.VELOCIDAD_MIN_KMH
                if (!parado) km += kmEntre(a.latitud, a.longitud, b.latitud, b.longitud)
            }
            recorrido += PuntoKm(km, b, corte = i == 0 && recorrido.isNotEmpty())
        }
    }
    return if (km > 0) recorrido else emptyList()
}

/**
 * La línea de [desde] a [hasta] (km) con un punto como mucho en cada una de [columnas]: el de mayor [valor],
 * para que en una ruta larga no se pierda ninguna curva. Un corte dentro de una columna pasa a su punto.
 */
fun lineaDe(recorrido: List<PuntoKm>, desde: Double, hasta: Double, columnas: Int, valor: (PuntoKm) -> Double): List<PuntoKm> {
    val ancho = (hasta - desde) / columnas
    val linea = mutableListOf<PuntoKm>()
    var columna = -1
    var mejor: PuntoKm? = null
    var corte = false
    fun cerrar() {
        mejor?.let { linea += PuntoKm(it.km, it.punto, corte) }
        mejor = null
        corte = false
    }
    for (p in recorrido) {
        if (p.km < desde || p.km > hasta) continue
        val n = ((p.km - desde) / ancho).toInt().coerceIn(0, columnas - 1)
        // Un corte cierra la columna: lo de antes y lo de después no se mezclan
        if (n != columna || p.corte) {
            cerrar()
            columna = n
            corte = p.corte
        }
        if (mejor == null || abs(valor(p)) > abs(valor(mejor!!))) mejor = p
    }
    cerrar()
    return linea
}

/**
 * Inclinación o velocidad a lo largo de la ruta, en una línea con ejes. La inclinación, izquierda hacia arriba
 * y derecha hacia abajo: la ruta avanza hacia la derecha de la pantalla, así que la izquierda del piloto queda
 * arriba. Al pasar un dedo se avisa por [alElegir] para señalar el punto en el mapa. La barra
 * de abajo es la ruta entera: con sus tiradores (o dos dedos, o doble toque) se amplía un trozo.
 */
class GraficaRuta @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    enum class Dato { INCLINACION, VELOCIDAD }

    var alElegir: ((PuntoResponse) -> Unit)? = null

    private var recorrido: List<PuntoKm> = emptyList()
    private var conLado = false
    private var dato = Dato.INCLINACION
    private var elegido: PuntoKm? = null

    // Lo que se ve, en km
    private var desde = 0.0
    private var ancho = 0.0
    private val total get() = recorrido.last().km
    private val minimo get() = max(1.0, total * PUNTOS_MINIMOS / recorrido.size).coerceAtMost(total)

    private val dp = resources.displayMetrics.density
    private val sp = dp * resources.configuration.fontScale
    private val colorTexto = MaterialColors.getColor(this, M.attr.colorOnSurface)
    private val colorAzul = MaterialColors.getColor(this, M.attr.colorPrimary)
    private val colorHueco = MaterialColors.getColor(this, M.attr.colorSurfaceContainerHighest)
    private val figtree = ResourcesCompat.getFont(context, R.font.figtree)
    private val relleno = Paint(Paint.ANTI_ALIAS_FLAG)
    private val trazo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val rejilla = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = dp
        color = MaterialColors.getColor(this@GraficaRuta, M.attr.colorOutlineVariant)
    }
    private val textoEje = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12 * sp
        typeface = figtree
        color = MaterialColors.getColor(this@GraficaRuta, M.attr.colorOnSurfaceVariant)
    }
    private val textoValor = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 17 * sp
        color = MaterialColors.getColor(this@GraficaRuta, M.attr.colorOnSurface)
        typeface = Typeface.create(figtree, Typeface.BOLD)
    }

    fun pintar(nuevo: List<PuntoKm>) {
        recorrido = nuevo
        conLado = nuevo.any { it.punto.lado != null }
        if (nuevo.isNotEmpty()) ver(0.0, total)
        describir()
    }

    fun mostrar(nuevo: Dato) {
        dato = nuevo
        describir()
        invalidate()
    }

    /** Enseña [nuevoAncho] km a partir de [nuevoDesde], sin salirse de la ruta ni ampliar más que los datos. */
    private fun ver(nuevoDesde: Double, nuevoAncho: Double) {
        ancho = nuevoAncho.coerceIn(minimo, total)
        desde = nuevoDesde.coerceIn(0.0, total - ancho)
        elegido = null
        invalidate()
    }

    /** Amplía [curva], con un poco de lo de antes y lo de después, y la deja elegida. */
    fun mostrarCurva(curva: Curva) {
        val margen = max(MARGEN_CURVA_KM, curva.hasta - curva.desde)
        val nuevoAncho = (curva.hasta - curva.desde + 2 * margen).coerceIn(minimo, total)
        ver((curva.desde + curva.hasta - nuevoAncho) / 2, nuevoAncho)
        elegido = curva.maximo
        alElegir?.invoke(curva.maximo.punto)
    }

    /** Con signo: a la derecha, negativa (hacia abajo). */
    private fun valor(p: PuntoKm) = when {
        dato == Dato.VELOCIDAD -> p.punto.velocidad
        p.punto.lado == "DERECHA" -> -p.punto.inclinacion
        else -> p.punto.inclinacion
    }

    private fun textoDe(p: PuntoKm): String = when {
        dato == Dato.VELOCIDAD -> Formato.velocidad(p.punto.velocidad)
        !conLado || p.punto.inclinacion < 1 -> Formato.gradosEnteros(p.punto.inclinacion)
        p.punto.lado == "IZQUIERDA" -> "${Formato.gradosEnteros(p.punto.inclinacion)} izquierda"
        else -> "${Formato.gradosEnteros(p.punto.inclinacion)} derecha"
    }

    private fun describir() {
        val mayor = recorrido.maxByOrNull { abs(valor(it)) } ?: return
        val nombre = if (dato == Dato.INCLINACION) "inclinación" else "velocidad"
        contentDescription = "Gráfica de $nombre. Máxima: ${textoDe(mayor)}, en el kilómetro ${Formato.numero(mayor.km)}"
    }

    // ---------- Dibujo ----------

    private val izquierdaPlano
        get() = textoEje.measureText(if (dato == Dato.VELOCIDAD) "000 km/h " else "000 ") + 2 * dp
    private val derechaPlano get() = width - 4 * dp
    private val arribaPlano get() = textoValor.textSize * 1.6f + textoEje.textSize * 1.4f
    private val abajoBarra get() = height - textoEje.textSize * 1.8f
    private val arribaBarra get() = abajoBarra - ALTO_BARRA * dp
    private val abajoPlano get() = arribaBarra - textoEje.textSize * 2.2f

    private fun xDe(km: Double) = izquierdaPlano + ((km - desde) / ancho).toFloat() * (derechaPlano - izquierdaPlano)
    private fun kmDe(x: Float) = desde + (x - izquierdaPlano) / (derechaPlano - izquierdaPlano) * ancho

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (recorrido.isEmpty()) return
        val dosLados = dato == Dato.INCLINACION && conLado
        // La escala es la de toda la ruta: al ampliar no cambia
        val paso = if (dato == Dato.INCLINACION) 20 else 40
        val tope = (ceil(recorrido.maxOf { abs(valor(it)) } / paso).toInt().coerceAtLeast(2) * paso).toDouble()
        val arriba = arribaPlano
        val abajo = abajoPlano
        val cero = if (dosLados) (arriba + abajo) / 2 else abajo
        fun yDe(v: Double) = cero - (v / tope * (cero - arriba)).toFloat()

        // Ejes: unas pocas líneas finas con su número
        textoEje.textAlign = Paint.Align.RIGHT
        val marcas = listOf(0.0, tope / 2, tope) + if (dosLados) listOf(-tope / 2, -tope) else emptyList()
        marcas.forEach { v ->
            val y = yDe(v)
            canvas.drawLine(izquierdaPlano, y, derechaPlano, y, rejilla)
            val unidad = if (dato == Dato.INCLINACION) "°" else " km/h"
            canvas.drawText("${abs(v).toInt()}$unidad", izquierdaPlano - 6 * dp, y + textoEje.textSize * 0.35f, textoEje)
        }
        textoEje.textAlign = Paint.Align.LEFT
        if (dato == Dato.INCLINACION) {
            canvas.drawText(if (dosLados) "Izquierda" else "Inclinación", izquierdaPlano, arriba - 6 * dp, textoEje)
        }
        if (dosLados) canvas.drawText("Derecha", izquierdaPlano, abajo + textoEje.textSize, textoEje)

        val columnas = max(1, ((derechaPlano - izquierdaPlano) / (2 * dp)).toInt())
        dibujarLinea(canvas, lineaDe(recorrido, desde, desde + ancho, columnas, ::valor), cero, ::yDe)

        // Kilómetros, debajo del plano
        val yKm = abajo + textoEje.textSize * if (dosLados) 2f else 1.4f
        textoEje.textAlign = Paint.Align.LEFT
        canvas.drawText(if (desde == 0.0) "0 km" else Formato.distancia(desde), izquierdaPlano, yKm, textoEje)
        textoEje.textAlign = Paint.Align.CENTER
        canvas.drawText(Formato.distancia(desde + ancho / 2), (izquierdaPlano + derechaPlano) / 2, yKm, textoEje)
        textoEje.textAlign = Paint.Align.RIGHT
        canvas.drawText(Formato.distancia(desde + ancho), derechaPlano, yKm, textoEje)

        dibujarElegido(canvas, arriba, abajo, ::yDe)
        dibujarBarra(canvas)

        textoEje.textAlign = Paint.Align.CENTER
        canvas.drawText("Pasa el dedo por la línea. Amplía con los tiradores", width / 2f, height - textoEje.textSize * 0.4f, textoEje)
    }

    private fun dibujarLinea(canvas: Canvas, linea: List<PuntoKm>, cero: Float, yDe: (Double) -> Float) {
        trazo.strokeWidth = 2.5f * dp
        if (dato == Dato.VELOCIDAD) {
            trozos(linea).forEach { trozo ->
                val camino = Path()
                trozo.forEachIndexed { i, p ->
                    if (i == 0) camino.moveTo(xDe(p.km), yDe(valor(p))) else camino.lineTo(xDe(p.km), yDe(valor(p)))
                }
                val fondo = Path(camino).apply {
                    lineTo(xDe(trozo.last().km), cero)
                    lineTo(xDe(trozo.first().km), cero)
                    close()
                }
                relleno.color = ColorUtils.setAlphaComponent(colorTexto, 28)
                canvas.drawPath(fondo, relleno)
                trazo.color = colorTexto
                canvas.drawPath(camino, trazo)
                if (trozo.size == 1) punto(canvas, xDe(trozo[0].km), yDe(valor(trozo[0])), 1.5f * dp, colorTexto)
            }
            return
        }
        // Cada tramo, del color de la mayor de sus dos inclinaciones
        linea.forEachIndexed { i, b ->
            val solo = (i == 0 || b.corte) && (i == linea.lastIndex || linea[i + 1].corte)
            if (solo) punto(canvas, xDe(b.km), yDe(valor(b)), 1.5f * dp, colorTumbada(b.punto.inclinacion))
            if (i == 0 || b.corte) return@forEachIndexed
            val a = linea[i - 1]
            trazo.color = colorTumbada(max(a.punto.inclinacion, b.punto.inclinacion))
            canvas.drawLine(xDe(a.km), yDe(valor(a)), xDe(b.km), yDe(valor(b)), trazo)
        }
    }

    private fun trozos(linea: List<PuntoKm>): List<List<PuntoKm>> {
        val trozos = mutableListOf<MutableList<PuntoKm>>()
        linea.forEach { p ->
            if (trozos.isEmpty() || p.corte) trozos += mutableListOf<PuntoKm>()
            trozos.last() += p
        }
        return trozos
    }

    private fun dibujarElegido(canvas: Canvas, arriba: Float, abajo: Float, yDe: (Double) -> Float) {
        val p = elegido ?: return
        val x = xDe(p.km)
        trazo.strokeWidth = 1.5f * dp
        trazo.color = colorAzul
        canvas.drawLine(x, arriba, x, abajo, trazo)
        punto(canvas, x, yDe(valor(p)), 6 * dp, colorAzul)
        val texto = "${textoDe(p)} · km ${Formato.numero(p.km)}"
        val mitad = textoValor.measureText(texto) / 2
        textoValor.textAlign = Paint.Align.CENTER
        canvas.drawText(texto, x.coerceIn(mitad, max(mitad, width - mitad)), textoValor.textSize, textoValor)
    }

    /** La ruta entera, con lo que se está viendo resaltado entre dos tiradores. */
    private fun dibujarBarra(canvas: Canvas) {
        val y = (arribaBarra + abajoBarra) / 2
        relleno.color = colorHueco
        canvas.drawRoundRect(RADIO_TIRADOR * dp, y - 4 * dp, width - RADIO_TIRADOR * dp, y + 4 * dp, 4 * dp, 4 * dp, relleno)
        val inicio = xBarra(desde)
        val fin = xBarra(desde + ancho)
        relleno.color = ColorUtils.setAlphaComponent(colorAzul, 110)
        canvas.drawRoundRect(inicio, y - 4 * dp, fin, y + 4 * dp, 4 * dp, 4 * dp, relleno)
        punto(canvas, inicio, y, RADIO_TIRADOR * dp, colorAzul)
        punto(canvas, fin, y, RADIO_TIRADOR * dp, colorAzul)
    }

    private fun xBarra(km: Double) = RADIO_TIRADOR * dp + (km / total).toFloat() * (width - 2 * RADIO_TIRADOR * dp)
    private fun kmBarra(x: Float) = (x - RADIO_TIRADOR * dp) / (width - 2 * RADIO_TIRADOR * dp) * total

    private fun punto(canvas: Canvas, x: Float, y: Float, radio: Float, color: Int) {
        relleno.color = color
        canvas.drawCircle(x, y, radio, relleno)
    }

    private fun colorTumbada(inclinacion: Double) =
        ContextCompat.getColor(context, MapaRutaHelper.colorPorTumbada(inclinacion))

    // ---------- Toques ----------

    private enum class Arrastre { PUNTO, INICIO, FIN, VENTANA }

    // Un dedo en horizontal es de la gráfica; en vertical, de la pantalla (si no, no se podría bajar)
    private var xInicial = 0f
    private var yInicial = 0f
    private var arrastre = Arrastre.PUNTO
    private var desdeInicial = 0.0
    private var pellizco: Pellizco? = null
    private var huboPellizco = false

    /** Cómo estaba la gráfica al apoyar el segundo dedo: [km] es lo que había entre los dos. */
    private class Pellizco(val km: Double, val ancho: Double, val separacion: Float)

    private fun centro(e: MotionEvent) = (e.getX(0) + e.getX(1)) / 2
    private fun separacion(e: MotionEvent) = max(hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1)), dp)

    private val dobleToque = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDoubleTap(e: MotionEvent): Boolean {
            if (e.y >= arribaBarra - MARGEN_TOQUE * dp) return false
            if (ancho < total) ver(0.0, total) else ver(kmDe(e.x) - total / 8, total / 4)
            huboPellizco = true // al levantar el dedo no se elige nada
            return true
        }
    })

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (recorrido.isEmpty()) return false
        if (event.actionMasked == MotionEvent.ACTION_DOWN) huboPellizco = false
        dobleToque.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                xInicial = event.x
                yInicial = event.y
                desdeInicial = desde
                arrastre = queToca(event.x, event.y)
                // Los tiradores se cogen al momento, sin esperar a ver hacia dónde va el dedo
                if (arrastre != Arrastre.PUNTO) parent.requestDisallowInterceptTouchEvent(true)
            }
            MotionEvent.ACTION_POINTER_DOWN -> if (event.pointerCount == 2) {
                parent.requestDisallowInterceptTouchEvent(true)
                pellizco = Pellizco(kmDe(centro(event)), ancho, separacion(event))
                huboPellizco = true
            }
            MotionEvent.ACTION_MOVE -> {
                val inicio = pellizco
                val horizontal = abs(event.x - xInicial)
                if (inicio != null && event.pointerCount >= 2) {
                    val nuevoAncho = (inicio.ancho * inicio.separacion / separacion(event)).coerceIn(minimo, total)
                    val parte = (centro(event) - izquierdaPlano) / (derechaPlano - izquierdaPlano)
                    ver(inicio.km - parte * nuevoAncho, nuevoAncho)
                } else if (!huboPellizco) {
                    when (arrastre) {
                        Arrastre.INICIO -> {
                            val fin = desde + ancho
                            val nuevo = kmBarra(event.x).coerceIn(0.0, max(0.0, fin - minimo))
                            ver(nuevo, fin - nuevo)
                        }
                        Arrastre.FIN -> ver(desde, kmBarra(event.x).coerceAtMost(total) - desde)
                        Arrastre.VENTANA -> ver(desdeInicial + kmBarra(event.x) - kmBarra(xInicial), ancho)
                        Arrastre.PUNTO -> if (horizontal > 4 * dp && horizontal > abs(event.y - yInicial)) {
                            parent.requestDisallowInterceptTouchEvent(true)
                            elegir(event.x)
                        }
                    }
                }
            }
            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> pellizco = null
            MotionEvent.ACTION_UP -> {
                pellizco = null
                if (!huboPellizco && arrastre == Arrastre.PUNTO) elegir(event.x)
            }
        }
        return true
    }

    private fun queToca(x: Float, y: Float): Arrastre {
        if (y < arribaBarra - MARGEN_TOQUE * dp) return Arrastre.PUNTO
        val aInicio = abs(x - xBarra(desde))
        val aFin = abs(x - xBarra(desde + ancho))
        return when {
            min(aInicio, aFin) > 24 * dp -> Arrastre.VENTANA
            aInicio <= aFin -> Arrastre.INICIO
            else -> Arrastre.FIN
        }
    }

    private fun elegir(x: Float) {
        val km = kmDe(x)
        val visibles = lineaDe(
            recorrido, desde, desde + ancho,
            max(1, ((derechaPlano - izquierdaPlano) / (2 * dp)).toInt()), ::valor
        )
        val nuevo = visibles.minByOrNull { abs(it.km - km) } ?: return
        if (nuevo.punto === elegido?.punto) return
        elegido = nuevo
        alElegir?.invoke(nuevo.punto)
        invalidate()
    }

    private companion object {
        const val PUNTOS_MINIMOS = 40
        const val MARGEN_CURVA_KM = 0.3
        const val ALTO_BARRA = 28
        const val RADIO_TIRADOR = 10
        const val MARGEN_TOQUE = 8
    }
}

package com.example.trackifyandroidstudio

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.PathParser

/**
 * La moto de la app: con piloto y vista desde atrás, para que la derecha del piloto sea la de la pantalla.
 * En unidades del dibujo, el (0, 0) es donde la rueda toca el suelo y la y negativa va hacia arriba; mide unas
 * 110 de ancho y 200 de alto. Se dibuja recta: quien la usa gira el lienzo.
 */
class DibujoMoto(context: Context) {

    private enum class Tono(@ColorRes val color: Int) {
        NEGRO(R.color.moto_negro), CARENADO(R.color.moto_carenado), MEDIO(R.color.moto_medio),
        CLARO(R.color.moto_claro), BRILLO(R.color.moto_brillo), METAL(R.color.moto_metal),
        ROPA(R.color.moto_ropa), ROPA_SOMBRA(R.color.moto_ropa_sombra),
        PILOTO(R.color.moto_piloto), INTERMITENTE(R.color.moto_intermitente)
    }

    /** Media moto, la de la derecha; con [espejo] se repite al otro lado. El escape solo va en uno. */
    private class Pieza(val trazado: String, val tono: Tono, val espejo: Boolean = true)

    // El borde del mismo color tapa la línea que quedaría entre una pieza y su espejo
    private val pinceles = Tono.values().associateWith { tono ->
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, tono.color)
            style = Paint.Style.FILL_AND_STROKE
            strokeWidth = 0.5f
        }
    }
    private val formas: List<Triple<Path, Paint, Boolean>> = PIEZAS.map {
        Triple(PathParser.createPathFromPathData(it.trazado), pinceles.getValue(it.tono), it.espejo)
    }

    /** La silueta, algo más grande y por debajo de todo; en claro es transparente. */
    private val contorno = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.moto_contorno)
        style = Paint.Style.FILL_AND_STROKE
        strokeWidth = 4.5f
        strokeJoin = Paint.Join.ROUND
    }

    fun pintar(canvas: Canvas) {
        if (contorno.alpha > 0) formas.forEach { (forma, _, espejo) -> pintar(canvas, forma, contorno, espejo) }
        formas.forEach { (forma, pincel, espejo) -> pintar(canvas, forma, pincel, espejo) }
    }

    private fun pintar(canvas: Canvas, forma: Path, pincel: Paint, espejo: Boolean) {
        canvas.drawPath(forma, pincel)
        if (espejo) {
            canvas.save()
            canvas.scale(-1f, 1f)
            canvas.drawPath(forma, pincel)
            canvas.restore()
        }
    }

    companion object {
        // De atrás hacia delante
        private val PIEZAS = listOf(
            Pieza("M0-124L20-126L40-124L52-120L52-114L40-117L20-119L0-117Z", Tono.METAL),
            Pieza("M39-126L55-122L55-112L39-117Z", Tono.NEGRO),
            Pieza("M41-125L45-126L52-143L49-144Z", Tono.METAL),
            Pieza("M44-146C50-152 62-152 67-147C67-141 61-137 53-138C48-139 45-142 44-146Z", Tono.NEGRO),
            Pieza("M49-146C53-149 60-149 63-146C62-143 58-141 54-141C51-142 50-144 49-146Z", Tono.CLARO),
            Pieza("M0-80C9-80 13-76 13-68L13-13C13-5 8 0 0 0Z", Tono.NEGRO),
            Pieza("M3-74L10-66L10-62L3-69ZM3-60L11-51L11-47L3-55ZM3-45L11-36L11-32L3-40ZM3-30L11-21L11-17L3-25ZM3-15L10-8L8-5L3-10Z", Tono.CLARO),
            Pieza("M14-62L19-62L21-33L15-31L14-36Z", Tono.MEDIO),
            Pieza("M15-42L25-41L25-35L15-34Z", Tono.METAL),
            Pieza("M0-118L15-118C23-112 26-102 23-92L17-80L0-78Z", Tono.METAL),
            Pieza("M20-70L29-79L38-74L33-55L24-50L18-56Z", Tono.MEDIO, espejo = false),
            Pieza("M22-68L30-76L33-74L25-53L20-57Z", Tono.BRILLO, espejo = false),
            Pieza("M18-56L24-50L30-53L26-60L20-60Z", Tono.NEGRO, espejo = false),
            Pieza("M17-52L33-50L33-46L17-47Z", Tono.METAL),
            Pieza("M8-104L20-106C30-102 38-94 39-86C39-81 36-76 33-74L22-78L15-90Z", Tono.ROPA),
            Pieza("M27-88C33-90 39-88 39-83C39-76 36-66 33-58L22-60C22-68 23-80 27-88Z", Tono.ROPA_SOMBRA),
            Pieza("M30-87C35-89 38-86 38-82L36-74L30-75Z", Tono.MEDIO),
            Pieza("M22-64L34-62L35-50L37-43L21-43L21-50Z", Tono.NEGRO),
            Pieza("M23-58L33-56L33-54L23-56Z", Tono.CLARO),
            Pieza("M0-108L14-106C18-102 19-98 17-94L8-79L0-77Z", Tono.CARENADO),
            Pieza("M0-108L14-106C17-103 17-101 16-99L0-102Z", Tono.MEDIO),
            Pieza("M0-94L13-97L10-91L0-88Z", Tono.PILOTO),
            Pieza("M0-79L6-79L5-70L0-70Z", Tono.METAL),
            Pieza("M0-72L9-72L8-60L0-60Z", Tono.BRILLO),
            Pieza("M6-78L19-81L20-78L7-75Z", Tono.METAL),
            Pieza("M18-83L25-84L25-77L19-77Z", Tono.INTERMITENTE),
            Pieza("M22-153C32-154 39-147 44-136L48-128L40-120L31-126L24-138Z", Tono.ROPA_SOMBRA),
            Pieza("M38-133C43-138 50-134 51-127L52-115L43-114L38-122Z", Tono.ROPA),
            Pieza("M42-123L54-121L55-111L43-111Z", Tono.NEGRO),
            Pieza("M0-162L10-161C20-159 29-155 31-148C31-138 25-126 20-104L0-101Z", Tono.ROPA),
            Pieza("M20-157C26-155 31-152 31-147C30-138 26-128 23-118L18-122C22-134 23-146 20-157Z", Tono.ROPA_SOMBRA),
            Pieza("M0-156L7-156C9-148 8-138 5-128L0-126Z", Tono.CLARO),
            Pieza("M0-122L4-122L3-108L0-108Z", Tono.ROPA_SOMBRA),
            Pieza("M0-168L11-167L13-158L0-155Z", Tono.NEGRO),
            Pieza("M0-197C11-197 18-189 18-179C18-171 15-165 11-161L0-159Z", Tono.CARENADO),
            Pieza("M0-197C4-197 5-190 5-180L4-163L0-162Z", Tono.CLARO),
            Pieza("M8-194C15-190 18-184 18-178L16-170C15-179 13-187 8-194Z", Tono.MEDIO),
            Pieza("M0-168L13-169L11-162L0-160Z", Tono.NEGRO),
        )
    }
}

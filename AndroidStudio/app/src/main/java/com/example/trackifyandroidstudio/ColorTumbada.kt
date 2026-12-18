package com.example.trackifyandroidstudio

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Color de la tumbada, igual que en la web: verde recto, amarillo a 22°, naranja a 38°
 * y rojo desde 52°. Entre medias se mezcla poco a poco. Mismo color a los dos lados.
 * En modo claro los mismos tonos son más oscuros, para que se lean sobre fondo blanco.
 */
object ColorTumbada {

    private val limites = listOf(0.0, 22.0, 38.0, 52.0)
    private val coloresOscuro =
        listOf(0xFF4ADE80.toInt(), 0xFFFACC15.toInt(), 0xFFFB923C.toInt(), 0xFFF87171.toInt())
    private val coloresClaro =
        listOf(0xFF15803D.toInt(), 0xFFB7791F.toInt(), 0xFFEA580C.toInt(), 0xFFDC2626.toInt())

    private val tramosOscuro = limites.zip(coloresOscuro)
    private val tramosClaro = limites.zip(coloresClaro)

    /** Verde, amarillo, naranja y rojo del tema. */
    fun colores(oscuro: Boolean): List<Int> = if (oscuro) coloresOscuro else coloresClaro

    fun argb(grados: Double, oscuro: Boolean = true): Int {
        val tramos = if (oscuro) tramosOscuro else tramosClaro
        val g = abs(grados).takeIf { it.isFinite() } ?: 0.0
        val (fin, colorFin) = tramos.last()
        if (g >= fin) return colorFin
        val i = tramos.indexOfLast { it.first <= g }
        val (desde, colorDesde) = tramos[i]
        val (hasta, colorHasta) = tramos[i + 1]
        return mezclar(colorDesde, colorHasta, (g - desde) / (hasta - desde))
    }

    private fun mezclar(a: Int, b: Int, t: Double): Int {
        fun canal(desplazamiento: Int): Int {
            val ca = (a shr desplazamiento) and 0xFF
            val cb = (b shr desplazamiento) and 0xFF
            return (ca + (cb - ca) * t).roundToInt() shl desplazamiento
        }
        return (0xFF shl 24) or canal(16) or canal(8) or canal(0)
    }
}

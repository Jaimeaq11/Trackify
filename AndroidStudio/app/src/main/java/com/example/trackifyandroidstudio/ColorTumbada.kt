package com.example.trackifyandroidstudio

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Color de la tumbada, igual que en la web: verde recto, amarillo a 22°, naranja a 38°
 * y rojo desde 52°. Entre medias se mezcla poco a poco. Mismo color a los dos lados.
 */
object ColorTumbada {

    private val tramos = listOf(
        0.0 to 0xFF4ADE80.toInt(),
        22.0 to 0xFFFACC15.toInt(),
        38.0 to 0xFFFB923C.toInt(),
        52.0 to 0xFFF87171.toInt()
    )

    fun argb(grados: Double): Int {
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

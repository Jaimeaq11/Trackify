package com.example.trackifyandroidstudio

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Decide cuándo avisar de que la ruta lleva un rato sin GPS. No sabe nada de Android: se le pasa la hora.
 *
 * Avisa a los 3 min (un túnel normal no llega) y solo una vez, hasta que vuelva la señal. Si se pierde con la
 * moto ya parada (comiendo bajo techo) no avisa: ahí no hay recorrido que perder.
 */
class AvisoSinGps {

    companion object {
        const val ESPERA_MS = 3 * 60_000L
    }

    private var perdidoMs: Long? = null
    private var perdidoParado = false

    /** Desde cuándo falta el GPS si hay que tener el aviso puesto; null si no. */
    var desdeMs: Long? = null
        private set

    fun reiniciar() {
        perdidoMs = null
        desdeMs = null
    }

    /** Un dato de la fuente. Devuelve true si hay que poner o quitar el aviso. */
    fun dato(ahora: Long, conGps: Boolean, parado: Boolean): Boolean {
        if (conGps) {
            val habiaAviso = desdeMs != null
            reiniciar()
            return habiaAviso
        }
        val perdido = perdidoMs ?: ahora.also {
            perdidoMs = it
            perdidoParado = parado
        }
        if (desdeMs != null || perdidoParado || ahora - perdido < ESPERA_MS) return false
        desdeMs = perdido
        return true
    }
}

/** Con la hora, y no con los minutos, el aviso sigue siendo verdad cuando se mira más tarde. */
fun tituloSinGps(desdeMs: Long): String =
    "Sin señal GPS desde las " + SimpleDateFormat("H:mm", Locale.US).format(Date(desdeMs))

fun textoSinGps(origen: Origen?, ubicacionApagada: Boolean): String =
    "La ruta sigue, pero este tramo no saldrá en el mapa. " + when {
        origen == Origen.DISPOSITIVO -> "Comprueba que el dispositivo no tenga nada metálico encima."
        ubicacionApagada -> "Activa la ubicación del móvil."
        else -> "Lleva el móvil donde no quede tapado."
    }

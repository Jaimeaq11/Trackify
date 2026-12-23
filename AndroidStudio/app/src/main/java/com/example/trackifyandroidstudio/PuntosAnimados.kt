package com.example.trackifyandroidstudio

import android.graphics.Color
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.widget.TextView

/**
 * Tres puntos que se van dibujando detrás de un texto mientras algo está en marcha ("Buscando…").
 * Los que aún no tocan van transparentes y no quitados: así el texto no se mueve.
 */
class PuntosAnimados(private val vista: TextView) {

    private var texto: String? = null
    private var dibujados = 0

    private val paso = object : Runnable {
        override fun run() {
            dibujados = (dibujados + 1) % 4
            pintar()
            vista.postDelayed(this, PASO_MS)
        }
    }

    /** Se puede llamar las veces que haga falta: con el mismo texto, los puntos siguen por donde iban. */
    fun mostrar(nuevo: String) {
        if (texto != nuevo) {
            parar()
            texto = nuevo
            vista.postDelayed(paso, PASO_MS)
        }
        pintar()
    }

    /** Deja de animar; el texto de la vista lo pone después quien llama. */
    fun parar() {
        vista.removeCallbacks(paso)
        vista.contentDescription = null
        texto = null
        dibujados = 0
    }

    private fun pintar() {
        val base = texto ?: return
        val completo = SpannableString("$base...")
        completo.setSpan(
            ForegroundColorSpan(Color.TRANSPARENT),
            base.length + dibujados, completo.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        vista.text = completo
        // Para el lector de pantalla no hay puntos: así no lee el texto en cada paso
        vista.contentDescription = base
    }

    private companion object {
        const val PASO_MS = 400L
    }
}

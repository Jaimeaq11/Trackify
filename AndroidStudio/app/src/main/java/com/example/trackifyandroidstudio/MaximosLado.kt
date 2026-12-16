package com.example.trackifyandroidstudio

import kotlin.math.max

/** Mayor tumbada a cada lado durante una ruta, los dos en positivo (0 si no hubo curvas a ese lado). */
class MaximosLado {
    var izquierda = 0.0
        private set
    var derecha = 0.0
        private set

    /** Inclinación con signo: negativa = izquierda, positiva = derecha. */
    fun registrar(inclinacion: Double) {
        if (inclinacion < 0) izquierda = max(izquierda, -inclinacion) else derecha = max(derecha, inclinacion)
    }

    /** Para restaurar lo guardado en disco al recuperar una ruta. */
    fun restaurar(izquierda: Double, derecha: Double) {
        this.izquierda = izquierda
        this.derecha = derecha
    }

    fun reiniciar() = restaurar(0.0, 0.0)
}

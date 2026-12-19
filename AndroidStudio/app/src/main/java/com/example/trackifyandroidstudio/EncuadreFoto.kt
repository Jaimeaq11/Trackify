package com.example.trackifyandroidstudio

/**
 * Cuentas del recorte de la foto de perfil (sin nada de Android, para poder probarlas).
 * El círculo está quieto y lo que se mueve es la foto: se guarda qué punto de la foto,
 * en sus propios píxeles, queda en el centro del círculo, y cuánto está ampliada.
 */
class EncuadreFoto(var ancho: Int, var alto: Int) {

    /** Diámetro del círculo en la pantalla. Puede cambiar (al girar el móvil) sin perder el encuadre. */
    var diametro = 1f

    /** 1 = el lado corto de la foto ocupa justo el círculo. */
    var zoom = 1f
        private set
    var centroX = ancho / 2f
        private set
    var centroY = alto / 2f
        private set

    /** Píxeles de pantalla por cada píxel de la foto. */
    val escala get() = zoom * diametro / minOf(ancho, alto)

    /** Lado, en píxeles de la foto, del cuadrado que se guarda. */
    val lado get() = minOf(ancho, alto) / zoom
    val izquierda get() = centroX - lado / 2
    val arriba get() = centroY - lado / 2

    /** Mueve la foto lo que se ha movido el dedo. */
    fun mover(dx: Float, dy: Float) = colocar(zoom, centroX - dx / escala, centroY - dy / escala)

    /** Amplía dejando quieto el punto que se toca, medido desde el centro del círculo. */
    fun ampliar(nuevoZoom: Float, focoX: Float, focoY: Float) {
        val puntoX = centroX + focoX / escala
        val puntoY = centroY + focoY / escala
        zoom = nuevoZoom.coerceIn(1f, ZOOM_MAXIMO)
        colocar(zoom, puntoX - focoX / escala, puntoY - focoY / escala)
    }

    /** Gira la foto 90° a la derecha, con el mismo punto en el centro. */
    fun girar() {
        val x = centroX
        centroX = alto - centroY
        centroY = x
        ancho = alto.also { alto = ancho }
    }

    /** Pone un encuadre, sin dejar que la foto descubra un hueco dentro del círculo. */
    fun colocar(nuevoZoom: Float, x: Float, y: Float) {
        zoom = nuevoZoom.coerceIn(1f, ZOOM_MAXIMO)
        centroX = x.coerceIn(lado / 2, maxOf(lado / 2, ancho - lado / 2))
        centroY = y.coerceIn(lado / 2, maxOf(lado / 2, alto - lado / 2))
    }

    companion object {
        const val ZOOM_MAXIMO = 5f
        const val ZOOM_DOBLE_TOQUE = 2f
    }
}

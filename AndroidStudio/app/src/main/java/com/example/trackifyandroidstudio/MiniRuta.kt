package com.example.trackifyandroidstudio

/** La pestañita que sale encima de las pestañas mientras hay una ruta y no se está en Grabar. */
enum class EstadoMiniRuta(val texto: String) {
    GRABANDO("Grabando"),
    EN_PAUSA("Ruta en pausa"),
    SIN_GUARDAR("Ruta sin guardar"),
    GUARDANDO("Guardando la ruta…")
}

/** Qué pone la pestañita, o null si no sale. */
fun estadoMiniRuta(
    grabando: Boolean,
    pendiente: Boolean,
    subiendo: Boolean,
    enPausa: Boolean,
    enGrabar: Boolean
): EstadoMiniRuta? = when {
    enGrabar -> null
    subiendo -> EstadoMiniRuta.GUARDANDO
    pendiente -> EstadoMiniRuta.SIN_GUARDAR
    !grabando -> null
    enPausa -> EstadoMiniRuta.EN_PAUSA
    else -> EstadoMiniRuta.GRABANDO
}

/** La app se abre en Inicio, salvo que haya una ruta sin terminar: entonces, en Grabar. */
fun abrirEnGrabar(grabando: Boolean, pendiente: Boolean, subiendo: Boolean): Boolean = grabando || pendiente || subiendo

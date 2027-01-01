package com.example.trackifyandroidstudio

import java.io.Serializable

/** Quién ve una ruta. Sin [publicar], solo tú. */
data class Visibilidad(val publicar: Boolean, val ensenarInclinacion: Boolean) : Serializable {

    /** Con "Solo yo", la inclinación da igual: no la ve nadie. */
    fun distintaDe(otra: Visibilidad) =
        publicar != otra.publicar || (publicar && ensenarInclinacion != otra.ensenarInclinacion)
}

fun Visibilidad.texto(cuentaPublica: Boolean): String = when {
    !publicar -> "Solo yo"
    cuentaPublica -> "Todos"
    else -> "Seguidores"
}

/** Con la que sale una ruta al guardarla. Fuera de la comunidad no se publica nunca. */
fun visibilidadInicial(enComunidad: Boolean, elegida: Visibilidad?, porDefecto: Visibilidad): Visibilidad {
    val v = elegida ?: porDefecto
    return if (enComunidad) v else v.copy(publicar = false)
}

/** Si la ruta se empezó con otra cuenta, no se publica en esta sin que lo elija: ni vale lo que eligió la otra. */
fun visibilidadAlGuardar(enComunidad: Boolean, elegida: Visibilidad?, porDefecto: Visibilidad, esDeLaCuenta: Boolean): Visibilidad =
    if (esDeLaCuenta) visibilidadInicial(enComunidad, elegida, porDefecto) else porDefecto.copy(publicar = false)

/** Cómo está una ruta ya guardada, contando lo que aún espera internet en [pendiente]. */
fun visibilidadAlEditar(servidor: Publicada, pendiente: RutaPendiente?, porDefecto: Visibilidad): Visibilidad {
    val soloYo = Visibilidad(publicar = false, ensenarInclinacion = porDefecto.ensenarInclinacion)
    return when {
        pendiente?.retirar == true -> soloYo
        pendiente != null && pendiente.enMarcha && pendiente.publicar -> Visibilidad(true, pendiente.ensenarInclinacion)
        servidor.publicada -> Visibilidad(true, servidor.ensenarInclinacion ?: porDefecto.ensenarInclinacion)
        else -> soloYo
    }
}

/**
 * Si hay que mandar al servidor la de este móvil en vez de usar la suya: se cambió sin conexión, o se eligió antes de que
 * el servidor la guardara.
 */
fun mandaLaDelMovil(servidor: Visibilidad?, movil: Visibilidad?, sinSubir: Boolean) =
    movil != null && (sinSubir || servidor == null)

// ---------- Para guardarla en el móvil ----------

fun Visibilidad.aTexto() = "$publicar,$ensenarInclinacion"

fun visibilidadDesdeTexto(texto: String?): Visibilidad? {
    val valores = texto?.split(",")?.map { it.toBooleanStrictOrNull() ?: return null }
    return if (valores?.size == 2) Visibilidad(valores[0], valores[1]) else null
}

// ---------- Qué se dice al guardar sin poder terminar ----------

fun textoGuardadaEnElMovil(publicar: Boolean) =
    "Ruta guardada en el móvil. " + if (publicar) "Se subirá y se publicará sola con internet." else "Se subirá sola con internet."

/** La ruta ya está en el servidor, pero falta algo. */
fun textoPorTerminar(faltanFotos: Boolean, publicar: Boolean) = "Ruta guardada. " + when {
    !publicar -> "Las fotos que faltan se subirán solas."
    faltanFotos -> "Se publicará sola al subir las fotos."
    else -> "Se publicará sola con internet."
}

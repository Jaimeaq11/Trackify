package com.example.trackifyandroidstudio

/** Qué hace el botón principal de Grabar (Iniciar ruta o Conectar dispositivo). */
enum class AccionIniciar { GRABAR_DISPOSITIVO, GRABAR_MOVIL, CONECTAR }

/** Qué moto lleva una ruta grabada con el móvil al guardarla. */
sealed interface MotoAlGuardar {
    /** Una sola moto: va a esa, sin preguntar. */
    data class Directa(val id: Long) : MotoAlGuardar

    /** Varias: se enseña el campo Moto con esta ya elegida. */
    data class Elegir(val preseleccion: Long) : MotoAlGuardar

    /** Sin motos: la ruta se guarda sin ella y se le puede poner después, al editarla. */
    data object Ninguna : MotoAlGuardar
}

/**
 * Reglas del selector Móvil / Dispositivo de Grabar y la moto de la ruta.
 *
 * - Sin dispositivo vinculado: el móvil, aunque se puede mirar la opción Dispositivo (no se recuerda).
 * - Con dispositivo: lo último que eligió el usuario; si aún no ha elegido, el dispositivo.
 * - Con el dispositivo elegido pero sin conectar, primero hay que conectarlo: nunca se graba con el
 *   móvil sin querer.
 */
object EleccionFuente {

    /** Con qué se va a grabar. [guardada] = lo último que eligió el usuario, o null si nunca ha elegido. */
    fun elegida(guardada: Origen?, tieneDispositivos: Boolean, mirandoDispositivo: Boolean = false): Origen = when {
        tieneDispositivos -> guardada ?: Origen.DISPOSITIVO
        mirandoDispositivo -> Origen.DISPOSITIVO
        else -> Origen.MOVIL
    }

    /** Iniciar es para salir ya: no se pide la moto. Sin ella, la ruta se guarda sin moto y se le pone después. */
    fun alPulsarIniciar(elegida: Origen, dispositivoConectado: Boolean): AccionIniciar = when {
        elegida == Origen.MOVIL -> AccionIniciar.GRABAR_MOVIL
        dispositivoConectado -> AccionIniciar.GRABAR_DISPOSITIVO
        else -> AccionIniciar.CONECTAR
    }

    fun motoAlGuardar(motos: List<Long>, ultimaMovil: Long?): MotoAlGuardar = when {
        motos.isEmpty() -> MotoAlGuardar.Ninguna
        motos.size == 1 -> MotoAlGuardar.Directa(motos.first())
        ultimaMovil != null && ultimaMovil in motos -> MotoAlGuardar.Elegir(ultimaMovil)
        else -> MotoAlGuardar.Elegir(motos.first())
    }
}

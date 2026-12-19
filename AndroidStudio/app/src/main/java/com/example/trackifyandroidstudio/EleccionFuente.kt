package com.example.trackifyandroidstudio

/** Qué hace el botón principal de Telemetría (Iniciar ruta o Conectar dispositivo). */
enum class AccionIniciar { GRABAR_DISPOSITIVO, GRABAR_MOVIL, CONECTAR, PEDIR_MOTO }

/** Qué moto lleva una ruta grabada con el móvil al guardarla. */
sealed interface MotoAlGuardar {
    /** Una sola moto: va a esa, sin preguntar. */
    data class Directa(val id: Long) : MotoAlGuardar

    /** Varias: se enseña el campo Moto con esta ya elegida. */
    data class Elegir(val preseleccion: Long) : MotoAlGuardar

    /** Sin motos (p. ej. se borró la única a mitad de ruta): se guarda sin moto. */
    data object Ninguna : MotoAlGuardar
}

/**
 * Reglas del selector Móvil / Dispositivo de Telemetría y la moto de la ruta.
 *
 * - Sin dispositivo vinculado: siempre el móvil.
 * - Con dispositivo: lo último que eligió el usuario; si aún no ha elegido, el dispositivo.
 * - Con el dispositivo elegido pero sin conectar, primero hay que conectarlo: nunca se graba con el
 *   móvil sin querer.
 */
object EleccionFuente {

    /** Con qué se va a grabar. [guardada] = lo último que eligió el usuario, o null si nunca ha elegido. */
    fun elegida(guardada: Origen?, tieneDispositivos: Boolean): Origen =
        if (tieneDispositivos) guardada ?: Origen.DISPOSITIVO else Origen.MOVIL

    /** [motosEnCache] = null si aún no se sabe cuántas motos tiene (sin red y sin caché): se deja grabar. */
    fun alPulsarIniciar(elegida: Origen, dispositivoConectado: Boolean, motosEnCache: Int?): AccionIniciar =
        when {
            elegida == Origen.DISPOSITIVO ->
                if (dispositivoConectado) AccionIniciar.GRABAR_DISPOSITIVO else AccionIniciar.CONECTAR
            motosEnCache == 0 -> AccionIniciar.PEDIR_MOTO
            else -> AccionIniciar.GRABAR_MOVIL
        }

    fun motoAlGuardar(motos: List<Long>, ultimaMovil: Long?): MotoAlGuardar = when {
        motos.isEmpty() -> MotoAlGuardar.Ninguna
        motos.size == 1 -> MotoAlGuardar.Directa(motos.first())
        ultimaMovil != null && ultimaMovil in motos -> MotoAlGuardar.Elegir(ultimaMovil)
        else -> MotoAlGuardar.Elegir(motos.first())
    }
}

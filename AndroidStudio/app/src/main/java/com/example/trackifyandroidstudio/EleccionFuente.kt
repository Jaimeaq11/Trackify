package com.example.trackifyandroidstudio

/** Qué hace el botón Iniciar. */
enum class AccionIniciar { GRABAR_DISPOSITIVO, GRABAR_MOVIL, PREGUNTAR_CONECTAR, PEDIR_MOTO }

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
 * Reglas para elegir con qué se graba (sin preguntar en el caso normal) y la moto de la ruta.
 *
 * - Sin dispositivo vinculado: siempre el móvil (antes, si no tiene ninguna moto, se le pide una).
 * - Con dispositivo conectado: el dispositivo.
 * - Con dispositivo vinculado sin conectar: se pregunta (Conectar / Grabar con el móvil), para que
 *   nadie grabe con el móvil sin querer por olvidarse de conectarlo.
 */
object EleccionFuente {

    /** [motosEnCache] = null si aún no se sabe cuántas motos tiene (sin red y sin caché): se deja grabar. */
    fun alPulsarIniciar(tieneDispositivos: Boolean, dispositivoConectado: Boolean, motosEnCache: Int?): AccionIniciar =
        when {
            dispositivoConectado -> AccionIniciar.GRABAR_DISPOSITIVO
            tieneDispositivos -> AccionIniciar.PREGUNTAR_CONECTAR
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

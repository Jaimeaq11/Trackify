package com.example.trackifyandroidstudio

/**
 * De dónde salen los datos de una ruta: el dispositivo Trackify por Bluetooth (ConexionBle)
 * o los sensores del propio móvil (SensoresMovil). Las dos dan la misma Telemetria, así que
 * GrabacionRuta, GrabacionService y la subida no necesitan saber cuál es.
 */
interface FuenteTelemetria {
    val origen: Origen

    /** true mientras está dando datos. */
    val lista: Boolean

    /** Su GPS tiene señal: hay posición y velocidad. */
    val conGps: Boolean

    /** Estado para la pantalla y la notificación ("Conectado · Listo para rodar", "Esperando señal GPS…"…). */
    val textoEstado: String
    val esError: Boolean

    /** Apagada por el usuario (Bluetooth, ubicación o su permiso): no dará datos hasta que la active. */
    val apagada: Boolean

    /** Tipo de servicio en primer plano que necesita (ServiceInfo.FOREGROUND_SERVICE_TYPE_*). */
    val tipoServicio: Int

    fun añadirObservador(observador: ObservadorFuente)
    fun quitarObservador(observador: ObservadorFuente)

    /** Al iniciar o reanudar la ruta (y al recuperarla): se pone a dar datos si no lo estaba. */
    fun empezar()

    /** Al pausar o terminar la ruta. */
    fun parar()
}

/** Quien quiere enterarse de lo que pasa en una fuente. */
interface ObservadorFuente {
    fun onEstadoFuente(fuente: FuenteTelemetria) {}
    fun onTelemetria(telemetria: Telemetria) {}
}

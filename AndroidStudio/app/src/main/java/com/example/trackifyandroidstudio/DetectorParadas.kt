package com.example.trackifyandroidstudio

/**
 * Deduce cuándo la moto está parada (comida, gasolinera…) a partir de la velocidad o de la falta de datos,
 * y cuánto tiempo ha estado parada. No sabe nada de Android: se le pasa la hora en cada llamada.
 *
 * Es parada tras 2 min sin llegar a 10 km/h (un semáforo no cuenta), o 2 min sin datos del dispositivo
 * (se apaga con el contacto). Sin GPS no se sabe la velocidad (túnel), así que se esperan 10 min.
 * La parada cuenta desde que empezó, no desde que se detecta. Se sigue al mantener 10 km/h durante 2 s.
 */
class DetectorParadas {

    companion object {
        const val VELOCIDAD_EN_MARCHA_KMH = 10.0
        const val PARADO_MS = 2 * 60_000L
        const val SIN_GPS_MS = 10 * 60_000L
        const val EN_MARCHA_MS = 2_000L
        /** Más tiempo que esto sin un dato: no están llegando. */
        private const val HUECO_DATOS_MS = 3_000L
    }

    /** Lo que se guarda en disco para recuperar la ruta en plena parada. [desdeMs] = 0 si no hay parada. */
    data class Estado(val desdeMs: Long = 0L, val acumuladoMs: Long = 0L)

    val parado: Boolean get() = paradaDesdeMs != null

    private var sinDatosEsParada = false
    private var paradaDesdeMs: Long? = null
    private var acumuladoMs = 0L       // paradas ya terminadas
    private var ultimoDatoMs = 0L
    private var ultimaMarchaMs = 0L    // última vez que se sabe que iba en marcha
    private var lentoDesdeMs: Long? = null
    private var rapidoDesdeMs: Long? = null

    fun iniciar(ahora: Long, origen: Origen) = restaurar(Estado(), ahora, origen)

    fun restaurar(estado: Estado, ahora: Long, origen: Origen) {
        // El dispositivo se apaga con la moto; del móvil siempre llegan datos, así que su falta no dice nada
        sinDatosEsParada = origen == Origen.DISPOSITIVO
        paradaDesdeMs = estado.desdeMs.takeIf { it > 0L }
        acumuladoMs = estado.acumuladoMs
        empezarAMirar(ahora)
    }

    fun estado() = Estado(paradaDesdeMs ?: 0L, acumuladoMs)

    /** Tiempo parado hasta [ahora], con la parada en curso. */
    fun paradoMs(ahora: Long): Long =
        acumuladoMs + (paradaDesdeMs?.let { (ahora - it).coerceAtLeast(0L) } ?: 0L)

    /** Un dato de la fuente. Devuelve true si ha empezado o terminado una parada. */
    fun dato(ahora: Long, velocidadKmh: Double, conGps: Boolean): Boolean {
        val seguido = ahora - ultimoDatoMs <= HUECO_DATOS_MS
        ultimoDatoMs = ahora
        if (!conGps || velocidadKmh < VELOCIDAD_EN_MARCHA_KMH) {
            rapidoDesdeMs = null
            lentoDesdeMs = if (conGps) lentoDesdeMs ?: ahora else null
            return revisar(ahora)
        }

        val desde = rapidoDesdeMs?.takeIf { seguido } ?: ahora
        rapidoDesdeMs = desde
        // Un salto suelto del GPS no es ponerse en marcha
        if (ahora - desde < EN_MARCHA_MS) return false
        ultimaMarchaMs = ahora
        lentoDesdeMs = null
        val inicioParada = paradaDesdeMs ?: return false
        acumuladoMs += (desde - inicioParada).coerceAtLeast(0L)
        paradaDesdeMs = null
        return true
    }

    /** Se llama también cada pocos segundos, porque con el dispositivo apagado no llega ningún dato. */
    fun revisar(ahora: Long): Boolean {
        if (parado) return false
        val lento = lentoDesdeMs
        val sinDatos = ahora - ultimoDatoMs > HUECO_DATOS_MS
        val (desde, limite) = when {
            lento != null -> lento to PARADO_MS
            sinDatos && sinDatosEsParada -> ultimoDatoMs to PARADO_MS
            else -> ultimaMarchaMs to SIN_GPS_MS
        }
        if (ahora - desde < limite) return false
        paradaDesdeMs = desde
        return true
    }

    /** Al pulsar Finalizar: el tiempo se para y la parada en curso se cierra ahí. */
    fun pausar(ahora: Long) {
        acumuladoMs = paradoMs(ahora)
        if (parado) paradaDesdeMs = ahora
    }

    /** "Seguir grabando": el rato del diálogo no cuenta, ni como marcha ni como parada. */
    fun reanudar(ahora: Long) {
        if (parado) paradaDesdeMs = ahora
        empezarAMirar(ahora)
    }

    private fun empezarAMirar(ahora: Long) {
        ultimoDatoMs = ahora
        ultimaMarchaMs = ahora
        lentoDesdeMs = null
        rapidoDesdeMs = null
    }
}

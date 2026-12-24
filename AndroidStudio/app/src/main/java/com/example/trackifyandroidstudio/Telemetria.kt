package com.example.trackifyandroidstudio

/** Con qué se graba la ruta: el dispositivo Trackify (ESP32) o solo el móvil. */
enum class Origen { DISPOSITIVO, MOVIL }

/**
 * Un dato de telemetría, venga del dispositivo o de los sensores del móvil.
 * La inclinación va con signo: derecha positiva, izquierda negativa.
 */
data class Telemetria(
    val latitud: Double,
    val longitud: Double,
    val velocidad: Double,
    val inclinacion: Double,
    val maxInclinacion2s: Double,
    /** false = sin señal GPS: la velocidad no se sabe (0 no significa parado). */
    val conGps: Boolean = true,
    /** Satélites que usa el GPS del dispositivo; null con el móvil o si no lo dice. */
    val satelites: Int? = null,
    /** Precisión (HDOP) del GPS del dispositivo: 1 es muy buena, más de 5 mala; null como [satelites]. */
    val hdop: Double? = null
) {
    companion object {
        /**
         * Lee una trama de datos del ESP32: "lat,lon,vel,inclinacion[,maxInclinacion2s[,satelites,hdop]]".
         * Devuelve null si no tiene al menos 4 campos.
         */
        fun desdeTrama(trama: String): Telemetria? {
            val partes = trama.trim().split(",")
            if (partes.size < 4) return null

            val inclinacionActual = partes[3].toDoubleOrNull() ?: 0.0
            val latitud = partes[0].toDoubleOrNull() ?: 0.0
            val longitud = partes[1].toDoubleOrNull() ?: 0.0
            return Telemetria(
                latitud = latitud,
                longitud = longitud,
                velocidad = partes[2].toDoubleOrNull() ?: 0.0,
                inclinacion = inclinacionActual,
                // maxInclinacion2s viene en el 5º campo; si no estuviera, se usa la inclinación actual
                maxInclinacion2s = if (partes.size >= 5) {
                    partes[4].toDoubleOrNull() ?: inclinacionActual
                } else {
                    inclinacionActual
                },
                // El ESP32 manda 0,0 mientras el GPS no tiene señal
                conGps = latitud != 0.0 || longitud != 0.0,
                satelites = partes.getOrNull(5)?.toIntOrNull(),
                hdop = partes.getOrNull(6)?.toDoubleOrNull()
            )
        }
    }
}

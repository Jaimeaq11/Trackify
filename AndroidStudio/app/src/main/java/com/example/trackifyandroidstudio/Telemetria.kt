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
    val maxInclinacion2s: Double
) {
    companion object {
        /**
         * Lee una trama de datos del ESP32: "lat,lon,vel,inclinacion[,maxInclinacion2s]".
         * Devuelve null si no tiene al menos 4 campos.
         */
        fun desdeTrama(trama: String): Telemetria? {
            val partes = trama.trim().split(",")
            if (partes.size < 4) return null

            val inclinacionActual = partes[3].toDoubleOrNull() ?: 0.0
            return Telemetria(
                latitud = partes[0].toDoubleOrNull() ?: 0.0,
                longitud = partes[1].toDoubleOrNull() ?: 0.0,
                velocidad = partes[2].toDoubleOrNull() ?: 0.0,
                inclinacion = inclinacionActual,
                // maxInclinacion2s viene en el 5º campo; si no estuviera, se usa la inclinación actual
                maxInclinacion2s = if (partes.size >= 5) {
                    partes[4].toDoubleOrNull() ?: inclinacionActual
                } else {
                    inclinacionActual
                }
            )
        }
    }
}

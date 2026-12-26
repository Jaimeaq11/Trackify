package com.example.trackifyandroidstudio

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat

/** Por qué no se ve la posición en el mapa de Grabar antes de salir (del móvil o del dispositivo). */
enum class AvisoPosicion(val texto: String, val seActiva: Boolean = false) {
    NINGUNO(""),
    BUSCANDO("Buscando tu posición…"),
    SIN_PERMISO("Activa la ubicación para verte en el mapa", true),
    UBICACION_APAGADA("Activa la ubicación para verte en el mapa", true),
    DISPOSITIVO_SIN_CONECTAR("Conecta el dispositivo para verte en el mapa"),
    DISPOSITIVO_SIN_GPS("Esperando la señal GPS del dispositivo…")
}

/** Con el dispositivo elegido la posición es la suya: la ubicación del móvil ni se usa ni se pide. */
fun avisoDispositivo(conectado: Boolean, conGps: Boolean): AvisoPosicion = when {
    !conectado -> AvisoPosicion.DISPOSITIVO_SIN_CONECTAR
    !conGps -> AvisoPosicion.DISPOSITIVO_SIN_GPS
    else -> AvisoPosicion.NINGUNO
}

/** La red sitúa enseguida pero a bulto: solo cuenta mientras el GPS no haya dicho nada hace poco. */
fun valePosicion(esGps: Boolean, msDesdeGps: Long?): Boolean = esGps || msDesdeGps == null || msDesdeGps > 15_000L

/**
 * Dónde está el móvil ahora, solo para enseñarlo en el mapa de Grabar (con Móvil elegido): no graba nada ni sale del móvil.
 * Va aparte de SensoresMovil, que es la fuente de la ruta. Quien lo usa lo para en cuanto el mapa no se ve.
 */
@SuppressLint("MissingPermission")
class PosicionActual(
    context: Context,
    /** exacta = false: es de hace rato; sirve para centrar el mapa, no para decir "estás aquí". */
    private val alMoverse: (latitud: Double, longitud: Double, exacta: Boolean) -> Unit,
    private val alCambiarAviso: (AvisoPosicion) -> Unit
) : LocationListener {

    private val contexto = context.applicationContext
    private val gestor = contexto.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private var activa = false
    private var ultimoGpsMs: Long? = null
    private var situado = false

    private fun tienePermiso() = SensoresMovil.permisos.any {
        ContextCompat.checkSelfPermission(contexto, it) == PackageManager.PERMISSION_GRANTED
    }

    fun empezar() {
        if (!activa && tienePermiso()) {
            activa = true
            ultimoGpsMs = null
            val proveedores = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .filter { it in gestor.allProviders }
            // Con permiso solo aproximado, el GPS da error y queda la red
            proveedores.forEach {
                try {
                    gestor.requestLocationUpdates(it, INTERVALO_MS, 0f, this, Looper.getMainLooper())
                } catch (_: SecurityException) {
                }
            }
            val ultima = ultimaConocida(proveedores)
            situado = ultima != null
            ultima?.let {
                alMoverse(it.latitude, it.longitude, antiguedadMs(it) < RECIENTE_MS)
            }
        }
        avisar()
    }

    fun parar() {
        if (!activa) return
        activa = false
        gestor.removeUpdates(this)
    }

    private fun ultimaConocida(proveedores: List<String>): Location? = proveedores.mapNotNull {
        try {
            gestor.getLastKnownLocation(it)
        } catch (_: SecurityException) {
            null
        }
    }.minByOrNull { antiguedadMs(it) }

    private fun antiguedadMs(posicion: Location) =
        (SystemClock.elapsedRealtimeNanos() - posicion.elapsedRealtimeNanos) / 1_000_000L

    private fun avisar() = alCambiarAviso(
        when {
            !tienePermiso() -> AvisoPosicion.SIN_PERMISO
            SensoresMovil.ubicacionApagada(contexto) -> AvisoPosicion.UBICACION_APAGADA
            !situado -> AvisoPosicion.BUSCANDO
            else -> AvisoPosicion.NINGUNO
        }
    )

    override fun onLocationChanged(location: Location) {
        if (!activa) return
        val ahora = SystemClock.elapsedRealtime()
        val esGps = location.provider == LocationManager.GPS_PROVIDER
        if (!valePosicion(esGps, ultimoGpsMs?.let { ahora - it })) return
        if (esGps) ultimoGpsMs = ahora
        situado = true
        alMoverse(location.latitude, location.longitude, true)
        avisar()
    }

    // En Android 10 o inferior estos métodos no tienen implementación por defecto
    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    override fun onProviderEnabled(provider: String) = avisar()
    override fun onProviderDisabled(provider: String) = avisar()

    private companion object {
        const val INTERVALO_MS = 2_000L
        const val RECIENTE_MS = 5 * 60_000L
    }
}

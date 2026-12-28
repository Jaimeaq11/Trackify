package com.example.trackifyandroidstudio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat

/**
 * Fuente de telemetría con los sensores del propio móvil: posición y velocidad del GPS
 * (1 vez por segundo) e inclinación con el giróscopo (unas 50 veces por segundo),
 * con la fórmula de CalculoTumbada. No necesita calibración.
 * Todo llega y se avisa en el hilo principal.
 */
@SuppressLint("MissingPermission")
object SensoresMovil : FuenteTelemetria, SensorEventListener, LocationListener {

    enum class Estado(val texto: String, val esError: Boolean = false) {
        PARADO("Se medirá con el móvil"),
        SIN_PERMISO("Trackify necesita tu ubicación para grabar con el móvil", true),
        SOLO_APROXIMADA("Trackify necesita tu ubicación precisa para grabar con el móvil", true),
        UBICACION_APAGADA("Activa la ubicación del móvil para grabar", true),
        ESPERANDO_GPS("Esperando señal GPS…"),
        LISTO("Midiendo con el móvil")
    }

    private const val INTERVALO_GPS_MS = 1_000L
    /** Sin posición nueva en este tiempo (túnel, garaje…) la velocidad deja de valer. */
    private const val GPS_CADUCADO_MS = 5_000L
    private const val PARADO_MS = 1.0 / 3.6     // por debajo de 1 km/h
    private const val PARADO_MIN_MS = 2_000L     // parado al menos 2 s para medir el error del giróscopo
    private const val TAU_GRAVEDAD_S = 1.0       // lento: que un bache no mueva la vertical

    private lateinit var appContext: Context
    private val observadores = mutableSetOf<ObservadorFuente>()

    var estado = Estado.PARADO
        private set
    private var midiendo = false

    var tieneGiroscopio = false
        private set

    // Último dato del GPS
    private var latitud = 0.0
    private var longitud = 0.0
    private var velocidadMs = 0.0
    private var ultimoFixMs = 0L
    private var paradoDesdeMs: Long? = null

    // Gravedad aparente que ve el móvil: el acelerómetro suavizado. No vale TYPE_GRAVITY, que quita la
    // aceleración de la curva y da la vertical de verdad (con ella la fórmula marcaría de más).
    private val gravedad = FloatArray(3)
    private val filtrosAcelerometro = List(3) { FiltroTiempo() }

    private val correccion = CorreccionGiro()
    private var estimador = EstimadorTumbada()
    private var pico = PicoVentana()

    val permisos = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun tienePermisos(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Permiso de ubicación aproximada pero no precisa: con él no llega el GPS. */
    fun soloAproximada(context: Context): Boolean =
        !tienePermisos(context) &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Texto para pedir el permiso que falta (precisa o cualquiera). */
    fun textoSinPermiso(context: Context): String =
        if (soloAproximada(context)) Estado.SOLO_APROXIMADA.texto else Estado.SIN_PERMISO.texto

    fun ubicacionApagada(context: Context): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return !LocationManagerCompat.isLocationEnabled(lm)
    }

    fun inicializar(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        tieneGiroscopio = sensores().getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null
    }

    private fun sensores() = appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private fun gps() = appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    // ---------- FuenteTelemetria ----------

    override val origen = Origen.MOVIL
    // Con la ubicación apagada, no: la última posición aún vale unos segundos y la pantalla se quedaba en "Grabando"
    override val lista: Boolean get() = midiendo && !apagada && gpsVigente(SystemClock.elapsedRealtime())
    override val conGps: Boolean get() = lista
    override val textoEstado: String get() = estado.texto
    override val esError: Boolean get() = estado.esError
    override val apagada: Boolean
        get() = estado == Estado.UBICACION_APAGADA || estado == Estado.SIN_PERMISO || estado == Estado.SOLO_APROXIMADA
    override val tipoServicio = ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION

    override fun añadirObservador(observador: ObservadorFuente) {
        observadores.add(observador)
        observador.onEstadoFuente(this)
    }

    override fun quitarObservador(observador: ObservadorFuente) {
        observadores.remove(observador)
    }

    override fun empezar() {
        if (midiendo) return
        if (!tienePermisos(appContext)) {
            cambiarEstado(if (soloAproximada(appContext)) Estado.SOLO_APROXIMADA else Estado.SIN_PERMISO)
            return
        }
        try {
            gps().requestLocationUpdates(LocationManager.GPS_PROVIDER, INTERVALO_GPS_MS, 0f, this, Looper.getMainLooper())
        } catch (_: Exception) {
            // Sin proveedor GPS (raro) o permiso retirado justo ahora
            cambiarEstado(Estado.SIN_PERMISO)
            return
        }
        val sm = sensores()
        sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
        sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }

        midiendo = true
        estimador = EstimadorTumbada()
        pico = PicoVentana()
        ultimoFixMs = 0L
        velocidadMs = 0.0
        // 0,0 es "sin posición": si no, hasta tener señal se grabaría la última de la ruta anterior
        latitud = 0.0
        longitud = 0.0
        cambiarEstado(estadoMidiendo())
    }

    override fun parar() {
        if (!midiendo) return
        midiendo = false
        sensores().unregisterListener(this)
        gps().removeUpdates(this)
        cambiarEstado(Estado.PARADO)
    }

    private fun estadoMidiendo(): Estado = when {
        ubicacionApagada(appContext) -> Estado.UBICACION_APAGADA
        !gpsVigente(SystemClock.elapsedRealtime()) -> Estado.ESPERANDO_GPS
        else -> Estado.LISTO
    }

    private fun cambiarEstado(nuevo: Estado) {
        if (nuevo == estado) return
        estado = nuevo
        observadores.toList().forEach { it.onEstadoFuente(this) }
    }

    // ---------- GPS ----------

    override fun onLocationChanged(location: Location) {
        if (!midiendo) return
        val ahora = SystemClock.elapsedRealtime()
        latitud = location.latitude
        longitud = location.longitude
        velocidadMs = if (location.hasSpeed()) location.speed.toDouble() else 0.0
        ultimoFixMs = ahora
        estimador.gps(if (location.hasBearing()) location.bearing.toDouble() else null, velocidadMs, ahora,
            medidoMs = location.elapsedRealtimeNanos / 1_000_000)
        paradoDesdeMs = if (velocidadMs < PARADO_MS) (paradoDesdeMs ?: ahora) else null
        cambiarEstado(estadoMidiendo())
    }

    // En Android 10 o inferior estos métodos no tienen implementación por defecto
    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

    override fun onProviderEnabled(provider: String) {
        if (midiendo) cambiarEstado(estadoMidiendo())
    }

    override fun onProviderDisabled(provider: String) {
        if (midiendo) cambiarEstado(estadoMidiendo())
    }

    // ---------- Sensores ----------

    override fun onSensorChanged(event: SensorEvent) {
        if (!midiendo) return
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                val ahora = SystemClock.elapsedRealtime()
                for (i in 0..2) gravedad[i] = filtrosAcelerometro[i].filtrar(event.values[i].toDouble(), ahora, TAU_GRAVEDAD_S).toFloat()
                // Sin giróscopo, el acelerómetro marca el ritmo: así también se nota que se ha perdido el GPS
                if (!tieneGiroscopio) {
                    revisarGps(ahora)
                    emitir(0.0, ahora)
                }
            }
            Sensor.TYPE_GYROSCOPE -> alGirar(event.values)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun alGirar(valores: FloatArray) {
        val ahora = SystemClock.elapsedRealtime()
        val giro = floatArrayOf(valores[0], valores[1], valores[2])
        revisarGps(ahora)
        val desde = paradoDesdeMs
        correccion.muestra(giro, parado = desde != null && ahora - desde >= PARADO_MIN_MS && gpsVigente(ahora))
        val giroVertical = CalculoTumbada.giroVertical(correccion.corregir(giro), gravedad)
        val velocidad = if (gpsVigente(ahora)) velocidadMs else 0.0
        emitir(estimador.giro(giroVertical, velocidad, ahora), ahora)
    }

    /** Sin posición nueva (túnel, garaje…) se vuelve a "Esperando señal GPS"; con la siguiente, a "Midiendo". */
    private fun revisarGps(ahora: Long) {
        if (estado == Estado.LISTO && !gpsVigente(ahora)) cambiarEstado(estadoMidiendo())
    }

    private fun gpsVigente(ahora: Long) = ultimoFixMs != 0L && ahora - ultimoFixMs < GPS_CADUCADO_MS

    private fun emitir(tumbada: Double, ahora: Long) {
        val conGps = gpsVigente(ahora)
        val velocidadKmh = if (conGps) velocidadMs * 3.6 else 0.0
        val telemetria = Telemetria(
            latitud = latitud,
            longitud = longitud,
            velocidad = velocidadKmh,
            inclinacion = tumbada,
            maxInclinacion2s = pico.registrar(tumbada, ahora),
            conGps = conGps
        )
        observadores.toList().forEach { it.onTelemetria(telemetria) }
    }
}

package com.example.trackifyandroidstudio

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import java.util.UUID

/**
 * Conexión Bluetooth con el ESP32, independiente de las pantallas.
 *
 * Vive mientras viva el proceso de la app (y GrabacionService lo mantiene vivo durante
 * una ruta), así que la conexión no se corta al cerrar la pantalla de telemetría.
 * Todo el estado se toca solo desde el hilo principal.
 */
@SuppressLint("MissingPermission")
object ConexionBle : FuenteTelemetria {

    enum class Estado(val texto: String, val esError: Boolean = false) {
        DESCONECTADO("Desconectado"),
        SIN_DISPOSITIVO("Aún no has vinculado ningún dispositivo. Hazlo en Perfil, en tu moto.", true),
        BUSCANDO("Buscando tu dispositivo…"),
        CONECTANDO("Conectando…"),
        CONECTADO("Conectado · Listo para rodar"),
        RECONECTANDO("Conexión perdida · Reconectando…", true),
        BLUETOOTH_APAGADO("Bluetooth desactivado", true),
        NO_ENCONTRADO("No se encontró el dispositivo. Comprueba que está encendido y cerca.", true),
        ERROR_ESCANEO("No se pudo buscar el dispositivo. Espera unos segundos y vuelve a intentarlo.", true),
        ERROR_CONEXION("No se pudo conectar con el dispositivo. Vuelve a intentarlo.", true),
        CONEXION_PERDIDA("Se ha perdido la conexión con el dispositivo", true)
    }

    /** Para las pantallas del Bluetooth: además de lo de cualquier fuente, el estado BLE y la calibración. */
    interface Observador : ObservadorFuente {
        fun onEstado(estado: Estado) {}
        fun onCalibracion(evento: String) {}
    }

    private val SERVICE_UUID = UUID.fromString("6E400001-B5A3-F393-E0A9-E50E24DCCA9E")
    private val RX_CHAR_UUID = UUID.fromString("6E400002-B5A3-F393-E0A9-E50E24DCCA9E")
    private val TX_CHAR_UUID = UUID.fromString("6E400003-B5A3-F393-E0A9-E50E24DCCA9E")
    private val CCCD_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    /** El firmware se anuncia como "Trackify-XXXXXX", con XXXXXX = serie sacada de la MAC del ESP32. */
    const val PREFIJO_NOMBRE = "Trackify-"
    private const val MAX_INTENTOS_CONEXION = 3
    private const val TIMEOUT_ESCANEO_MS = 30_000L
    private const val ESPERA_REINTENTO_MS = 3_000L
    private const val ESPERA_REINTENTO_PARADA_MS = 30_000L

    private lateinit var appContext: Context
    private val handler = Handler(Looper.getMainLooper())
    private val observadores = mutableSetOf<ObservadorFuente>()

    var estado = Estado.DESCONECTADO
        private set

    /** Mientras devuelva true (hay una ruta grabándose), si se pierde la conexión se vuelve a buscar el ESP32 sola. */
    var mantenerConexion: () -> Boolean = { false }

    /** Con la moto parada (y el dispositivo quizá sin corriente) se busca con más descanso, para gastar menos batería. */
    var buscarConCalma: () -> Boolean = { false }

    private var gatt: BluetoothGatt? = null
    private var rxCharacteristic: BluetoothGattCharacteristic? = null
    private var scanCallback: ScanCallback? = null
    private var timeoutEscaneo: Runnable? = null
    private var intentosConexion = 0
    private var conexionLista = false // true cuando ya hay servicios + notificaciones activas

    /** Serie del dispositivo al que se está conectado (o conectando); la ruta se guarda con ella. */
    var serieConectada: String? = null
        private set

    val estaConectado: Boolean get() = conexionLista && gatt != null && rxCharacteristic != null

    /** Buscando o conectando: no hace falta lanzar otra conexión. */
    val estaOcupado: Boolean get() = scanCallback != null || gatt != null

    val permisos: Array<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Android 12+: BLUETOOTH_SCAN va con neverForLocation, así que no hace falta ubicación
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            // Android 11 o inferior: el sistema exige ubicación para buscar dispositivos BLE
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    fun tienePermisos(context: Context): Boolean = permisos.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * En Android 11 o inferior, con la ubicación del sistema apagada la búsqueda BLE
     * no da error pero tampoco encuentra nada. Devuelve true si hay que pedir que la active.
     */
    fun faltaUbicacionActiva(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return false
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        return !LocationManagerCompat.isLocationEnabled(lm)
    }

    fun inicializar(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        ContextCompat.registerReceiver(
            appContext,
            receptorEstadoBluetooth,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    // ---------- FuenteTelemetria ----------

    override val origen = Origen.DISPOSITIVO
    override val lista: Boolean get() = estaConectado
    override val conGps: Boolean get() = estaConectado && ultimoDatoConGps
    private var ultimoDatoConGps = false
    override val textoEstado: String get() = estado.texto
    override val esError: Boolean get() = estado.esError
    override val apagada: Boolean get() = estado == Estado.BLUETOOTH_APAGADO
    override val tipoServicio = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE

    override fun añadirObservador(observador: ObservadorFuente) {
        observadores.add(observador)
        avisarEstado(observador)
    }

    override fun quitarObservador(observador: ObservadorFuente) {
        observadores.remove(observador)
    }

    /** Durante una ruta: si no hay conexión ni se está buscando, se busca el dispositivo. */
    override fun empezar() {
        if (!estaConectado && !estaOcupado) conectar()
    }

    /** La conexión se mantiene: sirve para la siguiente ruta o para calibrar. */
    override fun parar() {}

    private fun avisarEstado(observador: ObservadorFuente) {
        (observador as? Observador)?.onEstado(estado)
        observador.onEstadoFuente(this)
    }

    fun nombreBle(serie: String) = PREFIJO_NOMBRE + serie.uppercase()

    /** "Trackify-A1B2C3" → "A1B2C3"; null si no es un dispositivo Trackify. */
    fun serieDeNombre(nombre: String?): String? =
        nombre?.takeIf { it.startsWith(PREFIJO_NOMBRE) }?.removePrefix(PREFIJO_NOMBRE)?.uppercase()

    /** Corta la conexión a propósito (p. ej. al desvincular ese dispositivo de la cuenta). */
    fun desconectar() {
        handler.removeCallbacks(reintento)
        cerrarConexion()
        serieConectada = null
        cambiarEstado(Estado.DESCONECTADO)
    }

    // ---------- Conexión ----------

    /**
     * Busca los dispositivos Trackify vinculados a la cuenta y conecta con el primero que vea.
     * Los de otras personas se ignoran; con [serie], también el resto de los suyos. La pantalla ya ha pedido permisos y encendido el Bluetooth.
     */
    fun conectar(serie: String? = null) {
        handler.removeCallbacks(reintento)
        val adapter = (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        if (adapter == null) {
            cambiarEstado(Estado.ERROR_ESCANEO)
            return
        }
        if (!tienePermisos(appContext)) {
            cambiarEstado(Estado.DESCONECTADO)
            return
        }
        if (!adapter.isEnabled) {
            cambiarEstado(Estado.BLUETOOTH_APAGADO)
            programarReintento()
            return
        }

        val propios = SessionManager(appContext).obtenerDispositivos()
            .filter { serie == null || it.equals(serie, ignoreCase = true) }
            .map { nombreBle(it) }.toSet()
        if (propios.isEmpty()) {
            cambiarEstado(Estado.SIN_DISPOSITIVO)
            return
        }

        cerrarConexion()

        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            // Ocurre si el Bluetooth aún se está encendiendo
            fallo(Estado.ERROR_ESCANEO)
            return
        }

        cambiarEstado(if (mantenerConexion()) Estado.RECONECTANDO else Estado.BUSCANDO)

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val nombre = result.scanRecord?.deviceName ?: result.device.name ?: return
                handler.post {
                    if (scanCallback !== this || nombre !in propios) return@post
                    detenerEscaneo()
                    serieConectada = serieDeNombre(nombre)
                    if (!mantenerConexion()) cambiarEstado(Estado.CONECTANDO)
                    conectarGatt(result.device)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                handler.post {
                    if (scanCallback !== this) return@post
                    detenerEscaneo()
                    fallo(Estado.ERROR_ESCANEO)
                }
            }
        }
        scanCallback = callback

        val timeout = Runnable {
            if (scanCallback !== callback) return@Runnable
            detenerEscaneo()
            fallo(Estado.NO_ENCONTRADO)
        }
        timeoutEscaneo = timeout
        // Margen amplio: si el móvil se desconectó de golpe, el ESP32 tarda unos segundos
        // en darse cuenta y volver a anunciarse
        handler.postDelayed(timeout, TIMEOUT_ESCANEO_MS)

        // Búsqueda filtrada y en modo rápido (el modo por defecto escanea a ratos y tarda en encontrarlo)
        val filtros = propios.map { ScanFilter.Builder().setDeviceName(it).build() }
        val ajustes = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        scanner.startScan(filtros, ajustes, callback)
    }

    fun enviarComando(comando: String) {
        val rx = rxCharacteristic ?: return
        val bytes = comando.toByteArray(Charsets.UTF_8)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt?.writeCharacteristic(rx, bytes, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
        } else {
            @Suppress("DEPRECATION")
            rx.value = bytes
            @Suppress("DEPRECATION")
            gatt?.writeCharacteristic(rx)
        }
    }

    /** Durante una ruta un fallo no es definitivo: se vuelve a intentar solo cada pocos segundos. */
    private fun fallo(error: Estado) {
        if (mantenerConexion()) {
            cambiarEstado(Estado.RECONECTANDO)
            programarReintento()
        } else {
            cambiarEstado(error)
        }
    }

    private val reintento = Runnable {
        if (mantenerConexion() && !estaConectado && !estaOcupado) conectar()
    }

    private fun programarReintento() {
        if (!mantenerConexion()) return
        handler.removeCallbacks(reintento)
        handler.postDelayed(reintento, if (buscarConCalma()) ESPERA_REINTENTO_PARADA_MS else ESPERA_REINTENTO_MS)
    }

    private fun detenerEscaneo() {
        timeoutEscaneo?.let { handler.removeCallbacks(it) }
        timeoutEscaneo = null
        val callback = scanCallback ?: return
        scanCallback = null
        try {
            val adapter = (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
            adapter?.bluetoothLeScanner?.stopScan(callback)
        } catch (_: Exception) {
            // Con el Bluetooth apagándose, stopScan puede fallar: el escaneo ya está muerto igualmente
        }
    }

    /** Libera la conexión GATT anterior para que el siguiente intento empiece limpio. */
    private fun cerrarConexion() {
        detenerEscaneo()
        gatt?.let {
            it.disconnect()
            it.close()
        }
        gatt = null
        rxCharacteristic = null
        intentosConexion = 0
        conexionLista = false
        ultimoDatoConGps = false
    }

    private fun conectarGatt(device: BluetoothDevice) {
        intentosConexion++
        gatt = device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    private fun cambiarEstado(nuevo: Estado) {
        estado = nuevo
        observadores.toList().forEach { avisarEstado(it) }
    }

    // Si se apaga el Bluetooth del móvil, Android no siempre avisa por el callback GATT:
    // se escucha el estado del adaptador para limpiar la conexión y no dejarla "colgada".
    private val receptorEstadoBluetooth = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)) {
                BluetoothAdapter.STATE_TURNING_OFF, BluetoothAdapter.STATE_OFF -> {
                    cerrarConexion()
                    cambiarEstado(Estado.BLUETOOTH_APAGADO)
                    programarReintento()
                }
                // Si se vuelve a encender en mitad de una ruta, se reconecta sin esperar
                BluetoothAdapter.STATE_ON -> if (mantenerConexion() && !estaConectado && !estaOcupado) conectar()
            }
        }
    }

    // Los callbacks GATT llegan en un hilo de Binder: se pasa todo al hilo principal
    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            handler.post { alCambiarConexion(g, status, newState) }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            handler.post {
                if (g !== gatt) return@post
                // Antes un fallo aquí dejaba la app en "Conectando…" para siempre
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    g.disconnect()
                    return@post
                }
                g.requestMtu(128)
            }
        }

        override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) {
            handler.post { activarNotificaciones(g) }
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (characteristic.uuid == TX_CHAR_UUID) {
                val trama = value.toString(Charsets.UTF_8)
                handler.post { procesarTrama(trama) }
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            if (characteristic.uuid == TX_CHAR_UUID) {
                @Suppress("DEPRECATION")
                val trama = characteristic.getStringValue(0) ?: return
                handler.post { procesarTrama(trama) }
            }
        }
    }

    private fun alCambiarConexion(g: BluetoothGatt, status: Int, newState: Int) {
        if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
            if (g === gatt) g.discoverServices()
            return
        }
        if (newState != BluetoothProfile.STATE_DISCONNECTED && status == BluetoothGatt.GATT_SUCCESS) return

        val device = g.device
        g.close()
        if (gatt !== g) return // conexión antigua ya descartada
        gatt = null
        rxCharacteristic = null

        // Android suele fallar el primer intento justo después de una desconexión
        // (error 133): se reintenta solo, sin que el usuario tenga que volver a pulsar
        if (!conexionLista && intentosConexion < MAX_INTENTOS_CONEXION) {
            handler.postDelayed({ if (gatt == null && scanCallback == null) conectarGatt(device) }, 800)
            return
        }

        val seHabiaConectado = conexionLista
        intentosConexion = 0
        conexionLista = false
        fallo(if (seHabiaConectado) Estado.CONEXION_PERDIDA else Estado.ERROR_CONEXION)
    }

    private fun activarNotificaciones(g: BluetoothGatt) {
        if (g !== gatt) return
        val servicio = g.getService(SERVICE_UUID)
        val txCharacteristic = servicio?.getCharacteristic(TX_CHAR_UUID)
        val descriptor = txCharacteristic?.getDescriptor(CCCD_UUID)
        if (descriptor == null) {
            g.disconnect()
            return
        }
        rxCharacteristic = servicio.getCharacteristic(RX_CHAR_UUID)
        g.setCharacteristicNotification(txCharacteristic, true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            g.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
        } else {
            @Suppress("DEPRECATION")
            descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            @Suppress("DEPRECATION")
            g.writeDescriptor(descriptor)
        }

        conexionLista = true
        intentosConexion = 0
        cambiarEstado(Estado.CONECTADO)
    }

    /** Trama del ESP32: "CAL_..." (calibración) o de datos (ver [Telemetria.desdeTrama]). */
    private fun procesarTrama(trama: String) {
        val mensaje = trama.trim()
        if (mensaje.startsWith("CAL_")) {
            serieConectada?.let { Calibrados.apuntar(appContext, it, mensaje) }
            observadores.toList().forEach { (it as? Observador)?.onCalibracion(mensaje) }
            return
        }

        val telemetria = Telemetria.desdeTrama(mensaje) ?: return
        ultimoDatoConGps = telemetria.conGps
        observadores.toList().forEach { it.onTelemetria(telemetria) }
    }
}

package com.example.trackifyandroidstudio

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.*

@SuppressLint("MissingPermission")
class TelemetriaFragment : Fragment(R.layout.fragment_telemetria) {

    object BleTelemetryBridge {
        var onInclinacion: ((Double) -> Unit)? = null
        var onCalibracionEvento: ((String) -> Unit)? = null
        var onConexionCambiada: ((Boolean) -> Unit)? = null
        var enviarComando: ((String) -> Unit)? = null
        var estaConectado: (() -> Boolean)? = null
    }

    private val SERVICE_UUID = UUID.fromString("6E400001-B5A3-F393-E0A9-E50E24DCCA9E")
    private val RX_CHAR_UUID = UUID.fromString("6E400002-B5A3-F393-E0A9-E50E24DCCA9E")
    private val TX_CHAR_UUID = UUID.fromString("6E400003-B5A3-F393-E0A9-E50E24DCCA9E")
    private val CCCD_UUID    = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    private lateinit var rootView: View
    private lateinit var topAppBar: MaterialToolbar
    private lateinit var ivEstadoDispositivo: ImageView
    private lateinit var tvEstado: TextView
    private lateinit var tvInclinacion: TextView
    private lateinit var tvVelocidad: TextView
    private lateinit var tvTiempo: TextView
    private lateinit var tvAyudaIniciar: TextView
    private lateinit var btnConectarBle: MaterialButton
    private lateinit var btnIniciar: MaterialButton
    private lateinit var btnFinalizar: MaterialButton

    private var bluetoothGatt: BluetoothGatt? = null
    private var rxCharacteristic: BluetoothGattCharacteristic? = null
    private var timeoutEscaneo: Runnable? = null
    private var intentosConexion = 0
    private var conexionLista = false // true cuando ya hay servicios + notificaciones activas

    private companion object {
        const val NOMBRE_DISPOSITIVO = "Trackify_ESP32"
        const val MAX_INTENTOS_CONEXION = 3
        const val TIMEOUT_ESCANEO_MS = 30_000L
        const val VELOCIDAD_MIN_KMH = 3.0
    }

    // Si se apaga el Bluetooth del móvil, Android no siempre avisa por el callback GATT:
    // se escucha el estado del adaptador para limpiar la conexión y no dejarla "colgada".
    private val receptorEstadoBluetooth = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val estado = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
            if (estado == BluetoothAdapter.STATE_TURNING_OFF || estado == BluetoothAdapter.STATE_OFF) {
                cerrarConexion()
                if (!isAdded) return
                btnConectarBle.isEnabled = true
                mostrarEstadoDispositivo("Bluetooth desactivado", R.color.md_theme_error)
                actualizarControles()
                BleTelemetryBridge.onConexionCambiada?.invoke(false)
            }
        }
    }

    private val permisosBluetooth: Array<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    // Los permisos se piden en contexto: al pulsar "Conectar dispositivo", no al abrir la app
    private val pedirPermisosLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { resultado ->
        if (resultado.values.all { it }) {
            escanearYConectarESP32()
        } else {
            mostrarMensaje("Trackify necesita permiso de Bluetooth y ubicación para conectar con el dispositivo")
        }
    }

    private val activarBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK) {
            escanearYConectarESP32()
        } else {
            mostrarMensaje("Activa el Bluetooth para conectar con el dispositivo")
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var grabando = false
    private var subiendoRuta = false
    private var rutaPendiente = false // la subida falló y la ruta sigue en memoria
    private var segundos = 0L
    private var inicioCronometroMs = 0L // base de elapsedRealtime: el tiempo no se desfasa aunque el hilo vaya con retraso
    private var horaInicioRuta = ""
    private val listaPuntos = mutableListOf<PuntoRequest>()
    private var ultimoPuntoGuardadoMs = 0L

    private val formatoFechaHoraPunto = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
    private val formatoSoloFecha = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val formatoSoloHora = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private val callbackAtras = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            activity?.moveTaskToBack(true)
            if (grabando) mostrarMensaje("La ruta se sigue grabando")
        }
    }

    private val relojCronometro = object : Runnable {
        override fun run() {
            if (!grabando) return
            segundos = (SystemClock.elapsedRealtime() - inicioCronometroMs) / 1000
            actualizarCronometro()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        rootView = view.findViewById(R.id.rootTelemetria)
        topAppBar = view.findViewById(R.id.topAppBar)
        ivEstadoDispositivo = view.findViewById(R.id.ivEstadoDispositivo)
        tvEstado = view.findViewById(R.id.tvEstado)
        tvInclinacion = view.findViewById(R.id.tvInclinacion)
        tvVelocidad = view.findViewById(R.id.tvVelocidad)
        tvTiempo = view.findViewById(R.id.tvTiempo)
        tvAyudaIniciar = view.findViewById(R.id.tvAyudaIniciar)
        btnConectarBle = view.findViewById(R.id.btnConectarBle)
        btnIniciar = view.findViewById(R.id.btnIniciar)
        btnFinalizar = view.findViewById(R.id.btnFinalizar)

        actualizarNombrePiloto()
        mostrarEstadoDispositivo("Desconectado", R.color.md_theme_onSurface)
        actualizarControles()

        btnConectarBle.setOnClickListener { conectarDispositivo() }
        btnIniciar.setOnClickListener { iniciarRuta() }
        btnFinalizar.setOnClickListener { mostrarDialogoGuardarRuta() }

        // Atrás con una ruta en curso: la app pasa a segundo plano (como el botón de inicio)
        // en lugar de cerrarse y perder la ruta grabada
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, callbackAtras)

        BleTelemetryBridge.enviarComando = { comando -> calibrarESP32(comando) }
        BleTelemetryBridge.estaConectado = { estaConectadoESP32() }

        ContextCompat.registerReceiver(
            requireContext(),
            receptorEstadoBluetooth,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        try {
            requireContext().unregisterReceiver(receptorEstadoBluetooth)
        } catch (_: IllegalArgumentException) {
        }
    }

    /** Libera la conexión GATT anterior para que el siguiente intento empiece limpio. */
    private fun cerrarConexion() {
        timeoutEscaneo?.let { handler.removeCallbacks(it) }
        timeoutEscaneo = null
        bluetoothGatt?.let {
            it.disconnect()
            it.close()
        }
        bluetoothGatt = null
        rxCharacteristic = null
        intentosConexion = 0
        conexionLista = false
    }

    private fun conectarGatt(device: BluetoothDevice) {
        val appCtx = context?.applicationContext ?: return
        intentosConexion++
        bluetoothGatt = device.connectGatt(appCtx, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    /** Fuerza el cierre de un intento de conexión a medias; el callback decide si reintentar. */
    private fun abortarConexion(gatt: BluetoothGatt) {
        gatt.disconnect()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        // Al volver a esta pestaña (p. ej. tras editar el perfil) se refresca el nombre
        if (!hidden && isAdded) actualizarNombrePiloto()
    }

    private fun actualizarNombrePiloto() {
        val nombre = SessionManager(requireContext()).obtenerNombre()
        topAppBar.subtitle = nombre.ifBlank { null }
    }

    // ---------- Estado visual ----------

    private fun mostrarMensaje(
        texto: String,
        accion: String? = null,
        duracion: Int = Snackbar.LENGTH_LONG,
        onAccion: (() -> Unit)? = null
    ) {
        if (!isAdded) return
        val snackbar = Snackbar.make(rootView, texto, duracion)
        if (accion != null && onAccion != null) snackbar.setAction(accion) { onAccion() }
        snackbar.show()
    }

    private fun mostrarEstadoDispositivo(texto: String, @ColorRes color: Int) {
        val ctx = context ?: return
        tvEstado.text = texto
        tvEstado.setTextColor(ContextCompat.getColor(ctx, color))
        val colorIcono = if (estaConectadoESP32()) R.color.md_theme_secondary else R.color.md_theme_onSurfaceVariant
        ivEstadoDispositivo.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, colorIcono))
    }

    /** Un solo botón principal visible: Iniciar (deshabilitado sin dispositivo) o Finalizar. */
    private fun actualizarControles() {
        if (!isAdded) return
        val conectado = estaConectadoESP32()

        btnConectarBle.visibility = if (conectado) View.GONE else View.VISIBLE

        when {
            grabando -> {
                btnIniciar.visibility = View.GONE
                btnFinalizar.visibility = View.VISIBLE
                tvAyudaIniciar.visibility = View.GONE
            }
            rutaPendiente -> {
                btnIniciar.visibility = View.GONE
                btnFinalizar.visibility = View.VISIBLE
                tvAyudaIniciar.visibility = View.VISIBLE
                tvAyudaIniciar.text = "La ruta sigue en el móvil. Pulsa Finalizar ruta para guardarla o descartarla."
            }
            subiendoRuta -> {
                btnFinalizar.visibility = View.GONE
                btnIniciar.visibility = View.VISIBLE
                btnIniciar.isEnabled = false
                tvAyudaIniciar.visibility = View.VISIBLE
                tvAyudaIniciar.text = "Guardando la ruta…"
            }
            else -> {
                btnFinalizar.visibility = View.GONE
                btnIniciar.visibility = View.VISIBLE
                btnIniciar.isEnabled = conectado
                tvAyudaIniciar.visibility = if (conectado) View.GONE else View.VISIBLE
                tvAyudaIniciar.text = "Conecta el dispositivo para empezar una ruta"
            }
        }

        // Mantener la pantalla encendida mientras se graba
        rootView.keepScreenOn = grabando
        callbackAtras.isEnabled = grabando || rutaPendiente || subiendoRuta
    }

    // ---------- Bluetooth ----------

    private fun tienePermisosBluetooth(): Boolean {
        val ctx = context ?: return false
        return permisosBluetooth.all {
            ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun conectarDispositivo() {
        if (tienePermisosBluetooth()) {
            escanearYConectarESP32()
        } else {
            pedirPermisosLauncher.launch(permisosBluetooth)
        }
    }

    private fun escanearYConectarESP32() {
        val ctx = context ?: return
        val bluetoothManager = ctx.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = bluetoothManager.adapter
        if (adapter == null) {
            mostrarMensaje("Este móvil no tiene Bluetooth")
            return
        }

        if (!adapter.isEnabled) {
            activarBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            return
        }

        cerrarConexion()

        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            // Ocurre si el Bluetooth aún se está encendiendo
            mostrarEstadoDispositivo("El Bluetooth se está activando. Inténtalo en unos segundos.", R.color.md_theme_error)
            return
        }
        var dispositivoEncontrado = false

        mostrarEstadoDispositivo("Buscando dispositivo…", R.color.md_theme_onSurface)
        btnConectarBle.isEnabled = false

        val scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val nombre = result.scanRecord?.deviceName ?: result.device.name ?: return
                if (nombre == NOMBRE_DISPOSITIVO && !dispositivoEncontrado) {
                    dispositivoEncontrado = true
                    scanner.stopScan(this)
                    timeoutEscaneo?.let { handler.removeCallbacks(it) }
                    activity?.runOnUiThread {
                        if (isAdded) mostrarEstadoDispositivo("Conectando…", R.color.md_theme_onSurface)
                    }

                    conectarGatt(result.device)
                }
            }

            // Antes un fallo al escanear se confundía con "no se encontró el dispositivo"
            override fun onScanFailed(errorCode: Int) {
                timeoutEscaneo?.let { handler.removeCallbacks(it) }
                activity?.runOnUiThread {
                    if (!isAdded) return@runOnUiThread
                    btnConectarBle.isEnabled = true
                    mostrarEstadoDispositivo(
                        "No se pudo buscar el dispositivo. Espera unos segundos y vuelve a intentarlo.",
                        R.color.md_theme_error
                    )
                }
            }
        }

        val timeout = Runnable {
            if (!dispositivoEncontrado && isAdded) {
                scanner.stopScan(scanCallback)
                btnConectarBle.isEnabled = true
                mostrarEstadoDispositivo(
                    "No se encontró el dispositivo. Comprueba que está encendido y cerca.",
                    R.color.md_theme_error
                )
            }
        }
        timeoutEscaneo = timeout
        // Margen amplio: si el móvil se desconectó de golpe, el ESP32 tarda unos segundos
        // en darse cuenta y volver a anunciarse
        handler.postDelayed(timeout, TIMEOUT_ESCANEO_MS)

        // Búsqueda filtrada y en modo rápido (el modo por defecto escanea a ratos y tarda en encontrarlo)
        val filtros = listOf(ScanFilter.Builder().setDeviceName(NOMBRE_DISPOSITIVO).build())
        val ajustes = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        scanner.startScan(filtros, ajustes, scanCallback)
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                gatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                val device = gatt.device
                gatt.close()
                if (bluetoothGatt != gatt) return // conexión antigua ya descartada
                bluetoothGatt = null
                rxCharacteristic = null

                // Android suele fallar el primer intento justo después de una desconexión
                // (error 133): se reintenta solo, sin que el usuario tenga que volver a pulsar
                if (!conexionLista && intentosConexion < MAX_INTENTOS_CONEXION) {
                    handler.postDelayed({ if (isAdded) conectarGatt(device) }, 800)
                    return
                }

                val seHabiaConectado = conexionLista
                intentosConexion = 0
                conexionLista = false
                activity?.runOnUiThread {
                    if (!isAdded) return@runOnUiThread
                    btnConectarBle.isEnabled = true
                    mostrarEstadoDispositivo(
                        if (seHabiaConectado) "Se ha perdido la conexión con el dispositivo"
                        else "No se pudo conectar con el dispositivo. Vuelve a intentarlo.",
                        R.color.md_theme_error
                    )
                    actualizarControles()
                    BleTelemetryBridge.onConexionCambiada?.invoke(false)
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            // Antes un fallo aquí dejaba la app en "Conectando…" para siempre
            if (status != BluetoothGatt.GATT_SUCCESS) {
                abortarConexion(gatt)
                return
            }
            gatt.requestMtu(128)
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            val servicio = gatt.getService(SERVICE_UUID)
            val txCharacteristic = servicio?.getCharacteristic(TX_CHAR_UUID)
            val descriptor = txCharacteristic?.getDescriptor(CCCD_UUID)
            if (descriptor == null) {
                abortarConexion(gatt)
                return
            }
            rxCharacteristic = servicio.getCharacteristic(RX_CHAR_UUID)
            gatt.setCharacteristicNotification(txCharacteristic, true)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(descriptor)
            }

            conexionLista = true
            intentosConexion = 0
            activity?.runOnUiThread {
                if (!isAdded) return@runOnUiThread
                mostrarEstadoDispositivo("Conectado · Listo para rodar", R.color.md_theme_secondary)
                actualizarControles()
                BleTelemetryBridge.onConexionCambiada?.invoke(true)
            }
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (characteristic.uuid == TX_CHAR_UUID) {
                procesarTramaReal(value.toString(Charsets.UTF_8))
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            if (characteristic.uuid == TX_CHAR_UUID) {
                @Suppress("DEPRECATION")
                val trama = characteristic.getStringValue(0) ?: return
                procesarTramaReal(trama)
            }
        }
    }

    fun estaConectadoESP32(): Boolean = bluetoothGatt != null && rxCharacteristic != null

    fun calibrarESP32(comando: String) {
        // La pantalla de calibración ya comprueba la conexión y muestra su propio progreso
        if (!estaConectadoESP32()) return
        enviarComandoESP32(comando)
    }

    private fun enviarComandoESP32(comando: String) {
        val rx = rxCharacteristic ?: return
        val bytes = comando.toByteArray(Charsets.UTF_8)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            bluetoothGatt?.writeCharacteristic(rx, bytes, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
        } else {
            @Suppress("DEPRECATION")
            rx.value = bytes
            @Suppress("DEPRECATION")
            bluetoothGatt?.writeCharacteristic(rx)
        }
    }

    private fun procesarTramaReal(trama: String) {
        val mensaje = trama.trim()
        if (mensaje.startsWith("CAL_")) {
            activity?.runOnUiThread {
                if (isAdded) {
                    BleTelemetryBridge.onCalibracionEvento?.invoke(mensaje)
                }
            }
            return
        }

        val partes = mensaje.split(",")
        if (partes.size < 4) return

        val latitud = partes[0].toDoubleOrNull() ?: 0.0
        val longitud = partes[1].toDoubleOrNull() ?: 0.0
        val velocidad = partes[2].toDoubleOrNull() ?: 0.0
        val inclinacionActual = abs(partes[3].toDoubleOrNull() ?: 0.0)
        // maxInclinacion2s viene en el 5º campo (índice 4); si no estuviera disponible, fallback a inclinacionActual
        val maxInclinacion2s = if (partes.size >= 5) {
            abs(partes[4].toDoubleOrNull() ?: inclinacionActual)
        } else {
            inclinacionActual
        }

        activity?.runOnUiThread {
            if (!isAdded) return@runOnUiThread
            // Actualización visual en cada paquete (fluidez a ~5 Hz / cada 200 ms)
            tvInclinacion.text = Formato.inclinacion(inclinacionActual)
            tvVelocidad.text = Formato.velocidad(velocidad)
            BleTelemetryBridge.onInclinacion?.invoke(inclinacionActual)

            // Registro en BD cada 2000 ms usando el pico máximo de inclinación de la ventana
            if (grabando) {
                val ahoraMs = SystemClock.elapsedRealtime()
                if (ahoraMs - ultimoPuntoGuardadoMs >= 2000L || ultimoPuntoGuardadoMs == 0L) {
                    ultimoPuntoGuardadoMs = ahoraMs
                    listaPuntos.add(
                        PuntoRequest(
                            latitud = latitud,
                            longitud = longitud,
                            velocidad = velocidad,
                            inclinacion = maxInclinacion2s,
                            hora = formatoFechaHoraPunto.format(Date())
                        )
                    )
                }
            }
        }
    }

    // ---------- Grabación de ruta ----------

    private fun iniciarRuta() {
        if (!estaConectadoESP32()) {
            actualizarControles()
            return
        }
        grabando = true
        segundos = 0L
        inicioCronometroMs = SystemClock.elapsedRealtime()
        horaInicioRuta = formatoSoloHora.format(Date())
        listaPuntos.clear()
        ultimoPuntoGuardadoMs = 0L
        actualizarCronometro()

        mostrarEstadoDispositivo("Grabando ruta…", R.color.md_theme_primary)
        actualizarControles()
        handler.post(relojCronometro)
    }

    private fun reanudarGrabacion() {
        grabando = true
        rutaPendiente = false
        // Se continúa desde donde se paró (el rato del diálogo no cuenta)
        inicioCronometroMs = SystemClock.elapsedRealtime() - segundos * 1000
        mostrarEstadoDispositivo("Grabando ruta…", R.color.md_theme_primary)
        actualizarControles()
        handler.post(relojCronometro)
    }

    private fun mostrarDialogoGuardarRuta() {
        grabando = false
        handler.removeCallbacks(relojCronometro)

        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((24 * dp).toInt(), (12 * dp).toInt(), (24 * dp).toInt(), (4 * dp).toInt())
        }

        val tilNombre = TextInputLayout(ctx).apply {
            hint = "Nombre de la ruta"
            placeholderText = "Ej. Curvas de Aracena"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            setBoxCornerRadii(12 * dp, 12 * dp, 12 * dp, 12 * dp)
        }
        val etNombre = TextInputEditText(tilNombre.context).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        tilNombre.addView(etNombre)

        val tilDescripcion = TextInputLayout(ctx).apply {
            hint = "Notas (opcional)"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            setBoxCornerRadii(12 * dp, 12 * dp, 12 * dp, 12 * dp)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (12 * dp).toInt() }
        }
        val etDescripcion = TextInputEditText(tilDescripcion.context).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        tilDescripcion.addView(etDescripcion)

        container.addView(tilNombre)
        container.addView(tilDescripcion)

        val resumen = "Duración ${Formato.duracion(segundos)} · ${Formato.distancia(calcularDistanciaTotalKm(listaPuntos))}"

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Guardar ruta")
            .setMessage(resumen)
            .setView(container)
            .setCancelable(false)
            .setPositiveButton("Guardar") { _, _ ->
                cerrarTeclado(etNombre)
                val nombreFinal = etNombre.text?.toString()?.trim().orEmpty()
                    .ifEmpty { "Ruta del ${Formato.fecha(formatoSoloFecha.format(Date()))}" }
                val descFinal = etDescripcion.text?.toString()?.trim().orEmpty()
                finalizarYEnviarRuta(nombreFinal, descFinal)
            }
            .setNegativeButton("Seguir grabando") { _, _ ->
                cerrarTeclado(etNombre)
                reanudarGrabacion()
            }
            .setNeutralButton("Descartar") { _, _ ->
                cerrarTeclado(etNombre)
                confirmarDescartarRuta()
            }
            .show()
    }

    private fun confirmarDescartarRuta() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("¿Descartar la ruta?")
            .setMessage("Se perderán los datos grabados en esta salida. Esta acción no se puede deshacer.")
            .setCancelable(false)
            .setPositiveButton("Descartar") { _, _ ->
                reiniciarRuta()
                mostrarEstadoDispositivo(textoEstadoReposo(), colorEstadoReposo())
                actualizarControles()
                mostrarMensaje("Ruta descartada")
            }
            .setNegativeButton("Volver") { _, _ ->
                mostrarDialogoGuardarRuta()
            }
            .show()
    }

    private fun reiniciarRuta() {
        grabando = false
        rutaPendiente = false
        segundos = 0L
        listaPuntos.clear()
        ultimoPuntoGuardadoMs = 0L
        actualizarCronometro()
    }

    private fun textoEstadoReposo(): String =
        if (estaConectadoESP32()) "Conectado · Listo para rodar" else "Desconectado"

    private fun colorEstadoReposo(): Int =
        if (estaConectadoESP32()) R.color.md_theme_secondary else R.color.md_theme_onSurface

    private fun cerrarTeclado(view: View) {
        val imm = context?.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun finalizarYEnviarRuta(nombreRuta: String, descripcionRuta: String) {
        subiendoRuta = true
        rutaPendiente = false
        actualizarControles()

        val ahora = Date()
        val maxInclinacion = listaPuntos.maxOfOrNull { it.inclinacion } ?: 0.0
        val maxVelocidad = listaPuntos.maxOfOrNull { it.velocidad } ?: 0.0
        val distanciaRealKm = calcularDistanciaTotalKm(listaPuntos)

        val nuevaRuta = NuevaRutaRequest(
            nombre = nombreRuta,
            descripcion = descripcionRuta,
            fecha = formatoSoloFecha.format(ahora),
            horaInicio = horaInicioRuta.ifEmpty { formatoSoloHora.format(ahora) },
            horaFin = formatoSoloHora.format(ahora),
            distanciaKm = distanciaRealKm,
            duracionSegundos = segundos,
            velocidadMaxima = maxVelocidad,
            inclinacionMaxima = maxInclinacion,
            puntos = listaPuntos.toList()
        )

        val token = SessionManager(requireContext()).obtenerToken() ?: ""

        RetrofitClient.api.guardarRuta("Bearer $token", nuevaRuta).enqueue(object : Callback<Long> {
            override fun onResponse(call: Call<Long>, response: Response<Long>) {
                if (!isAdded) return
                subiendoRuta = false
                if (response.isSuccessful) {
                    reiniciarRuta()
                    mostrarEstadoDispositivo(textoEstadoReposo(), colorEstadoReposo())
                    actualizarControles()
                    mostrarMensaje("Ruta «$nombreRuta» guardada")
                } else {
                    errorAlGuardar(nombreRuta, descripcionRuta)
                }
            }

            override fun onFailure(call: Call<Long>, t: Throwable) {
                if (!isAdded) return
                subiendoRuta = false
                errorAlGuardar(nombreRuta, descripcionRuta)
            }
        })
    }

    /** Si falla la subida, la ruta no se pierde: se puede reintentar o volver a abrir el diálogo. */
    private fun errorAlGuardar(nombreRuta: String, descripcionRuta: String) {
        rutaPendiente = true
        actualizarControles()
        mostrarMensaje(
            "No se pudo guardar la ruta. Revisa tu conexión.",
            accion = "Reintentar",
            duracion = Snackbar.LENGTH_INDEFINITE
        ) {
            finalizarYEnviarRuta(nombreRuta, descripcionRuta)
        }
    }

    private fun calcularDistanciaTotalKm(puntos: List<PuntoRequest>): Double {
        var totalKm = 0.0
        for (i in 0 until puntos.size - 1) {
            val p1 = puntos[i]
            val p2 = puntos[i + 1]
            // Puntos sin señal GPS (0,0) no cuentan
            if ((p1.latitud == 0.0 && p1.longitud == 0.0) || (p2.latitud == 0.0 && p2.longitud == 0.0)) continue
            // Parado (semáforo, gasolinera…) el GPS "baila" unos metros y sumaba distancia falsa
            if (p1.velocidad < VELOCIDAD_MIN_KMH && p2.velocidad < VELOCIDAD_MIN_KMH) continue

            val r = 6371.0
            val dLat = Math.toRadians(p2.latitud - p1.latitud)
            val dLon = Math.toRadians(p2.longitud - p1.longitud)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                    cos(Math.toRadians(p1.latitud)) * cos(Math.toRadians(p2.latitud)) *
                    sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            totalKm += r * c
        }
        return (totalKm * 100).roundToInt() / 100.0
    }

    private fun actualizarCronometro() {
        tvTiempo.text = Formato.duracion(segundos)
    }

    override fun onDestroy() {
        super.onDestroy()
        grabando = false
        handler.removeCallbacks(relojCronometro)
        bluetoothGatt?.close()
        bluetoothGatt = null
    }
}

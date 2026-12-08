package com.example.trackifyandroidstudio

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.*
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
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
import android.view.inputmethod.InputMethodManager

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

    private lateinit var topAppBar: MaterialToolbar
    private lateinit var tvEstado: TextView
    private lateinit var tvInclinacion: TextView
    private lateinit var tvVelocidad: TextView
    private lateinit var tvTiempo: TextView
    private lateinit var btnConectarBle: MaterialButton
    private lateinit var btnIniciar: MaterialButton
    private lateinit var btnFinalizar: MaterialButton

    private var bluetoothGatt: BluetoothGatt? = null
    private var rxCharacteristic: BluetoothGattCharacteristic? = null

    private val activarBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK) {
            escanearYConectarESP32()
        } else {
            Toast.makeText(requireContext(), "Es necesario activar el Bluetooth para conectar", Toast.LENGTH_SHORT).show()
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var grabando = false
    private var segundos = 0L
    private var horaInicioRuta = ""
    private val listaPuntos = mutableListOf<PuntoRequest>()
    private var ultimoPuntoGuardadoMs = 0L

    private val formatoFechaHoraPunto = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
    private val formatoSoloFecha = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val formatoSoloHora = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private val relojCronometro = object : Runnable {
        override fun run() {
            if (!grabando) return
            segundos++
            actualizarCronometro()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        topAppBar = view.findViewById(R.id.topAppBar)
        tvEstado = view.findViewById(R.id.tvEstado)
        tvInclinacion = view.findViewById(R.id.tvInclinacion)
        tvVelocidad = view.findViewById(R.id.tvVelocidad)
        tvTiempo = view.findViewById(R.id.tvTiempo)
        btnConectarBle = view.findViewById(R.id.btnConectarBle)
        btnIniciar = view.findViewById(R.id.btnIniciar)
        btnFinalizar = view.findViewById(R.id.btnFinalizar)

        val nombrePiloto = SessionManager(requireContext()).obtenerNombre()
        topAppBar.subtitle = "Piloto: $nombrePiloto"
        actualizarEstiloBotonFinalizar(activo = false)

        pedirPermisosBluetooth()

        btnConectarBle.setOnClickListener { escanearYConectarESP32() }
        btnIniciar.setOnClickListener { iniciarRuta() }
        btnFinalizar.setOnClickListener { mostrarDialogoGuardarRuta() }

        BleTelemetryBridge.enviarComando = { comando -> calibrarESP32(comando) }
        BleTelemetryBridge.estaConectado = { estaConectadoESP32() }
    }

    private fun pedirPermisosBluetooth() {
        val permisos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }
        ActivityCompat.requestPermissions(requireActivity(), permisos, 101)
    }

    private fun escanearYConectarESP32() {
        val ctx = context ?: return
        val bluetoothManager = ctx.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = bluetoothManager.adapter
        if (adapter == null) {
            Toast.makeText(ctx, "Este móvil no soporta Bluetooth", Toast.LENGTH_SHORT).show()
            return
        }

        if (!adapter.isEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ActivityCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) {
                pedirPermisosBluetooth()
                return
            }
            val intentActivar = Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
            activarBluetoothLauncher.launch(intentActivar)
            return
        }

        bluetoothGatt?.close()
        bluetoothGatt = null

        val scanner = adapter.bluetoothLeScanner ?: return
        var dispositivoEncontrado = false

        tvEstado.text = "Buscando dispositivo Trackify..."
        btnConectarBle.isEnabled = false

        val scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val nombre = result.device.name ?: result.scanRecord?.deviceName ?: return
                if (nombre == "Trackify_ESP32" && !dispositivoEncontrado) {
                    dispositivoEncontrado = true
                    scanner.stopScan(this)
                    activity?.runOnUiThread {
                        if (isAdded) tvEstado.text = "Conectando con sensor..."
                    }

                    val appCtx = context?.applicationContext ?: return
                    bluetoothGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        result.device.connectGatt(appCtx, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
                    } else {
                        result.device.connectGatt(appCtx, false, gattCallback)
                    }
                }
            }
        }

        handler.postDelayed({
            if (!dispositivoEncontrado && isAdded) {
                scanner.stopScan(scanCallback)
                tvEstado.text = "Tiempo de espera agotado. Inténtalo de nuevo"
                btnConectarBle.isEnabled = true
                Toast.makeText(requireContext(), "No se encontró el dispositivo", Toast.LENGTH_SHORT).show()
            }
        }, 15000)

        scanner.startScan(scanCallback)
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                activity?.runOnUiThread { if (isAdded) tvEstado.text = "Descubriendo servicios..." }
                gatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                gatt.close()
                if (bluetoothGatt == gatt) {
                    bluetoothGatt = null
                    rxCharacteristic = null
                }
                activity?.runOnUiThread {
                    if (!isAdded) return@runOnUiThread
                    tvEstado.text = "Sensor desconectado (código: $status)"
                    tvEstado.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_error))
                    btnConectarBle.isEnabled = true
                    BleTelemetryBridge.onConexionCambiada?.invoke(false)
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) return
            gatt.requestMtu(128)
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            val servicio = gatt.getService(SERVICE_UUID) ?: return
            rxCharacteristic = servicio.getCharacteristic(RX_CHAR_UUID)
            val txCharacteristic = servicio.getCharacteristic(TX_CHAR_UUID) ?: return

            gatt.setCharacteristicNotification(txCharacteristic, true)
            val descriptor = txCharacteristic.getDescriptor(CCCD_UUID) ?: return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            } else {
                @Suppress("DEPRECATION")
                descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                gatt.writeDescriptor(descriptor)
            }

            activity?.runOnUiThread {
                if (!isAdded) return@runOnUiThread
                tvEstado.text = "Dispositivo conectado · Listo para rodar"
                tvEstado.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_secondary))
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
        if (!estaConectadoESP32()) {
            Toast.makeText(requireContext(), "Conecta el dispositivo primero desde Telemetría", Toast.LENGTH_SHORT).show()
            return
        }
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
        Toast.makeText(requireContext(), "Comando '$comando' enviado al sensor", Toast.LENGTH_SHORT).show()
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
            tvInclinacion.text = "${inclinacionActual}°"
            tvVelocidad.text = "$velocidad km/h"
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

    private fun iniciarRuta() {
        if (bluetoothGatt == null) {
            Toast.makeText(requireContext(), "Conecta primero el dispositivo por Bluetooth", Toast.LENGTH_SHORT).show()
            return
        }
        grabando = true
        segundos = 0L
        horaInicioRuta = formatoSoloHora.format(Date())
        listaPuntos.clear()
        ultimoPuntoGuardadoMs = 0L
        actualizarCronometro()

        btnIniciar.isEnabled = false
        actualizarEstiloBotonFinalizar(activo = true)
        tvEstado.text = "Grabando telemetría en vivo..."
        tvEstado.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_primary))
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
            hint = "Nombre de la ruta (ej. Curvas Aracena)"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            setBoxCornerRadii(12 * dp, 12 * dp, 12 * dp, 12 * dp)
        }
        val etNombre = TextInputEditText(tilNombre.context)
        tilNombre.addView(etNombre)

        val tilDescripcion = TextInputLayout(ctx).apply {
            hint = "Descripción o notas (opcional)"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            setBoxCornerRadii(12 * dp, 12 * dp, 12 * dp, 12 * dp)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (12 * dp).toInt()
            }
            layoutParams = params
        }
        val etDescripcion = TextInputEditText(tilDescripcion.context)
        tilDescripcion.addView(etDescripcion)

        container.addView(tilNombre)
        container.addView(tilDescripcion)

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Guardar ruta")
            .setMessage("Ponle un nombre a tu salida (${listaPuntos.size} puntos grabados):")
            .setView(container)
            .setCancelable(false)
            .setPositiveButton("Guardar") { _, _ ->
                cerrarTeclado(etNombre)
                val nombreFinal = etNombre.text?.toString()?.trim().orEmpty().ifEmpty { "Ruta Trackify" }
                val descExtra = etDescripcion.text?.toString()?.trim().orEmpty()
                val descFinal = if (descExtra.isEmpty()) {
                    "Grabada con sensor BLE (${listaPuntos.size} puntos)"
                } else {
                    "$descExtra (${listaPuntos.size} puntos)"
                }
                finalizarYEnviarRuta(nombreFinal, descFinal)
            }
            .setNegativeButton("Seguir grabando") { _, _ ->
                cerrarTeclado(etNombre)
                grabando = true
                handler.post(relojCronometro)
            }
            .show()
    }

    private fun cerrarTeclado(view: View) {
        val imm = context?.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun finalizarYEnviarRuta(nombreRuta: String, descripcionRuta: String) {
        actualizarEstiloBotonFinalizar(activo = false)
        tvEstado.text = "Subiendo ${listaPuntos.size} puntos reales..."
        tvEstado.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_onSurfaceVariant))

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
                btnIniciar.isEnabled = true
                if (response.isSuccessful) {
                    val idGuardado = response.body()
                    segundos = 0L
                    actualizarCronometro()
                    listaPuntos.clear()
                    tvEstado.text = "$nombreRuta (#$idGuardado) guardada"
                    tvEstado.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_secondary))
                    Toast.makeText(requireContext(), "Ruta #$idGuardado subida", Toast.LENGTH_LONG).show()
                } else {
                    tvEstado.text = "Error del servidor: ${response.code()}"
                    tvEstado.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_error))
                    actualizarEstiloBotonFinalizar(activo = true)
                }
            }

            override fun onFailure(call: Call<Long>, t: Throwable) {
                if (!isAdded) return
                btnIniciar.isEnabled = true
                actualizarEstiloBotonFinalizar(activo = true)
                tvEstado.text = "Sin conexión con el servidor: ${t.message}"
                tvEstado.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_error))
            }
        })
    }

    private fun actualizarEstiloBotonFinalizar(activo: Boolean) {
        val ctx = context ?: return
        btnFinalizar.isEnabled = activo
        if (activo) {
            btnFinalizar.backgroundTintList = ContextCompat.getColorStateList(ctx, R.color.md_theme_error)
            btnFinalizar.setTextColor(ContextCompat.getColor(ctx, R.color.md_theme_onError))
            btnFinalizar.iconTint = ContextCompat.getColorStateList(ctx, R.color.md_theme_onError)
        } else {
            btnFinalizar.backgroundTintList = ContextCompat.getColorStateList(ctx, R.color.md_theme_surfaceContainerHighest)
            btnFinalizar.setTextColor(ContextCompat.getColor(ctx, R.color.md_theme_onSurfaceVariant))
            btnFinalizar.iconTint = ContextCompat.getColorStateList(ctx, R.color.md_theme_onSurfaceVariant)
        }
    }

    private fun calcularDistanciaTotalKm(puntos: List<PuntoRequest>): Double {
        var totalKm = 0.0
        for (i in 0 until puntos.size - 1) {
            val p1 = puntos[i]
            val p2 = puntos[i + 1]
            if (p1.latitud == 0.0 || p2.latitud == 0.0) continue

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
        val mins = segundos / 60
        val secs = segundos % 60
        tvTiempo.text = String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
    }

    override fun onDestroy() {
        super.onDestroy()
        grabando = false
        handler.removeCallbacks(relojCronometro)
        bluetoothGatt?.close()
        bluetoothGatt = null
    }
}
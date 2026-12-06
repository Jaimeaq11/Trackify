package com.example.trackifyandroidstudio

import android.Manifest
import android.annotation.SuppressLint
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
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ActivityCompat
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.*
import android.widget.EditText
import android.widget.LinearLayout
import androidx.appcompat.app.AlertDialog

@SuppressLint("MissingPermission")
class MainActivity : AppCompatActivity() {

    // 1. Direcciones exactas de los canales Bluetooth del ESP32
    private val SERVICE_UUID = UUID.fromString("6E400001-B5A3-F393-E0A9-E50E24DCCA9E")
    private val RX_CHAR_UUID = UUID.fromString("6E400002-B5A3-F393-E0A9-E50E24DCCA9E") // Móvil -> ESP32 ("C1", "C2")
    private val TX_CHAR_UUID = UUID.fromString("6E400003-B5A3-F393-E0A9-E50E24DCCA9E") // ESP32 -> Móvil ("lat,lon,vel,inc")
    private val CCCD_UUID    = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb") // Interruptor de notificaciones

    // 2. Variables visuales
    private lateinit var tvEstado: TextView
    private lateinit var tvInclinacion: TextView
    private lateinit var tvVelocidad: TextView
    private lateinit var tvTiempo: TextView
    private lateinit var btnConectarBle: Button
    private lateinit var btnCalibrar1: Button
    private lateinit var btnCalibrar2: Button
    private lateinit var btnIniciar: Button
    private lateinit var btnFinalizar: Button

    // 3. Variables de control de la conexión Bluetooth
    private var bluetoothGatt: BluetoothGatt? = null
    private var rxCharacteristic: BluetoothGattCharacteristic? = null

    private val activarBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode == RESULT_OK) {
            escanearYConectarESP32()
        } else {
            Toast.makeText(this, "Es necesario activar el Bluetooth para conectar", Toast.LENGTH_SHORT).show()
        }
    }

    // 4. Variables de ruta y sesión
    private lateinit var sessionManager: SessionManager
    private val handler = Handler(Looper.getMainLooper())
    private var grabando = false
    private var segundos = 0L
    private var horaInicioRuta = ""
    private val listaPuntos = mutableListOf<PuntoRequest>()

    private val formatoFechaHoraPunto = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
    private val formatoSoloFecha = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val formatoSoloHora = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    // Reloj de 1 segundo para el cronómetro en pantalla
    private val relojCronometro = object : Runnable {
        override fun run() {
            if (!grabando) return
            segundos++
            actualizarCronometro()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        super.onCreate(savedInstanceState)

        sessionManager = SessionManager(this)
        if (sessionManager.obtenerToken() == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_main)

        tvEstado = findViewById(R.id.tvEstado)
        tvInclinacion = findViewById(R.id.tvInclinacion)
        tvVelocidad = findViewById(R.id.tvVelocidad)
        tvTiempo = findViewById(R.id.tvTiempo)
        btnConectarBle = findViewById(R.id.btnConectarBle)
        btnCalibrar1 = findViewById(R.id.btnCalibrar1)
        btnCalibrar2 = findViewById(R.id.btnCalibrar2)
        btnIniciar = findViewById(R.id.btnIniciar)
        btnFinalizar = findViewById(R.id.btnFinalizar)

        tvEstado.text = "Piloto: ${sessionManager.obtenerNombre()} | Desconectado"

        pedirPermisosBluetooth()

        btnConectarBle.setOnClickListener { escanearYConectarESP32() }
        btnCalibrar1.setOnClickListener { enviarComandoESP32("C1") }
        btnCalibrar2.setOnClickListener { enviarComandoESP32("C2") }
        btnIniciar.setOnClickListener { iniciarRuta() }
        btnFinalizar.setOnClickListener { mostrarDialogoGuardarRuta() }
        findViewById<Button>(R.id.btnVerHistorial).setOnClickListener {
            startActivity(Intent(this, HistorialActivity::class.java))
        }
        findViewById<Button>(R.id.btnCerrarSesion).setOnClickListener {
            confirmarCerrarSesion()
        }
    }

    // =========================================================================
    // BLOQUE BLUETOOTH BLE
    // =========================================================================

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
        ActivityCompat.requestPermissions(this, permisos, 101)
    }

    private fun escanearYConectarESP32() {
        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = bluetoothManager.adapter
        if (adapter == null) {
            Toast.makeText(this, "Este móvil no soporta Bluetooth", Toast.LENGTH_SHORT).show()
            return
        }

        if (!adapter.isEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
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

        tvEstado.text = "Buscando Trackify_ESP32..."
        btnConectarBle.isEnabled = false

        val scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val nombre = result.device.name ?: result.scanRecord?.deviceName ?: return
                if (nombre == "Trackify_ESP32" && !dispositivoEncontrado) {
                    dispositivoEncontrado = true
                    scanner.stopScan(this)
                    runOnUiThread { tvEstado.text = "Conectando con sensor..." }

                    bluetoothGatt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        result.device.connectGatt(
                            this@MainActivity,
                            false,
                            gattCallback,
                            BluetoothDevice.TRANSPORT_LE
                        )
                    } else {
                        result.device.connectGatt(this@MainActivity, false, gattCallback)
                    }
                }
            }
        }

        handler.postDelayed({
            if (!dispositivoEncontrado) {
                scanner.stopScan(scanCallback)
                tvEstado.text = "Tiempo de espera agotado. Inténtalo de nuevo"
                btnConectarBle.isEnabled = true
                Toast.makeText(this, "No se encontró el ESP32", Toast.LENGTH_SHORT).show()
            }
        }, 15000)

        scanner.startScan(scanCallback)
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_CONNECTED) {
                runOnUiThread { tvEstado.text = "Descubriendo servicios..." }
                gatt.discoverServices()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                gatt.close()
                if (bluetoothGatt == gatt) bluetoothGatt = null
                runOnUiThread {
                    tvEstado.text = "Sensor desconectado (código: $status)"
                    btnConectarBle.isEnabled = true
                    btnCalibrar1.isEnabled = false
                    btnCalibrar2.isEnabled = false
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

            runOnUiThread {
                tvEstado.text = "ESP32 Conectado (Listo para calibrar o rodar)"
                btnCalibrar1.isEnabled = true
                btnCalibrar2.isEnabled = true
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
        Toast.makeText(this, "Comando '$comando' enviado al sensor", Toast.LENGTH_SHORT).show()
    }

    // =========================================================================
    // BLOQUE DE DATOS REALES Y ENVÍO DE RUTA
    // =========================================================================

    private fun procesarTramaReal(trama: String) {
        val partes = trama.split(",")
        if (partes.size < 4) return

        val latitud = partes[0].toDoubleOrNull() ?: 0.0
        val longitud = partes[1].toDoubleOrNull() ?: 0.0
        val velocidad = partes[2].toDoubleOrNull() ?: 0.0
        val inclinacion = abs(partes[3].toDoubleOrNull() ?: 0.0)

        runOnUiThread {
            tvInclinacion.text = "${inclinacion}°"
            tvVelocidad.text = "$velocidad km/h"

            if (grabando) {
                listaPuntos.add(
                    PuntoRequest(
                        latitud = latitud,
                        longitud = longitud,
                        velocidad = velocidad,
                        inclinacion = inclinacion,
                        hora = formatoFechaHoraPunto.format(Date())
                    )
                )
            }
        }
    }

    private fun iniciarRuta() {
        if (bluetoothGatt == null) {
            Toast.makeText(this, "Conecta primero el ESP32 por Bluetooth", Toast.LENGTH_SHORT).show()
            return
        }
        grabando = true
        segundos = 0L
        horaInicioRuta = formatoSoloHora.format(Date())
        listaPuntos.clear()

        btnIniciar.isEnabled = false
        btnFinalizar.isEnabled = true
        tvEstado.text = "Grabando telemetría REAL..."
        handler.post(relojCronometro)
    }

    private fun mostrarDialogoGuardarRuta() {
        // Pausamos la grabación mientras escribes para no meter puntos parado
        grabando = false
        handler.removeCallbacks(relojCronometro)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 30, 50, 10)
        }

        val etNombre = EditText(this).apply {
            hint = "Nombre de la ruta (ej. Curvas Aracena)"
        }

        val etDescripcion = EditText(this).apply {
            hint = "Descripción o notas (opcional)"
        }

        layout.addView(etNombre)
        layout.addView(etDescripcion)

        AlertDialog.Builder(this)
            .setTitle("Guardar ruta")
            .setMessage("Ponle un nombre a tu salida (${listaPuntos.size} puntos grabados):")
            .setView(layout)
            .setCancelable(false)
            .setPositiveButton("Guardar") { _, _ ->
                val nombreFinal = etNombre.text.toString().trim().ifEmpty { "Ruta Trackify" }
                val descExtra = etDescripcion.text.toString().trim()
                val descFinal = if (descExtra.isEmpty()) {
                    "Grabada con sensor BLE (${listaPuntos.size} puntos)"
                } else {
                    "$descExtra (${listaPuntos.size} puntos)"
                }
                finalizarYEnviarRuta(nombreFinal, descFinal)
            }
            .setNegativeButton("Seguir grabando") { _, _ ->
                // Si pulsaste finalizar por error, reanuda el reloj y los puntos
                grabando = true
                handler.post(relojCronometro)
            }
            .show()
    }

    private fun finalizarYEnviarRuta(nombreRuta: String, descripcionRuta: String) {
        btnFinalizar.isEnabled = false
        tvEstado.text = "Subiendo ${listaPuntos.size} puntos reales..."

        val formatoSoloFecha = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val formatoSoloHora = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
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

        val token = SessionManager(this).obtenerToken() ?: ""

        RetrofitClient.api.guardarRuta("Bearer $token", nuevaRuta).enqueue(object : Callback<Long> {
            override fun onResponse(call: Call<Long>, response: Response<Long>) {
                btnIniciar.isEnabled = true
                if (response.isSuccessful) {
                    val idGuardado = response.body()
                    tvEstado.text = "$nombreRuta (#$idGuardado) guardada"
                    Toast.makeText(this@MainActivity, "Ruta #$idGuardado subida", Toast.LENGTH_LONG).show()
                } else {
                    tvEstado.text = "Error del servidor: ${response.code()}"
                    btnFinalizar.isEnabled = true
                }
            }

            override fun onFailure(call: Call<Long>, t: Throwable) {
                btnIniciar.isEnabled = true
                btnFinalizar.isEnabled = true
                tvEstado.text = "Sin conexión con el PC: ${t.message}"
            }
        })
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
        bluetoothGatt?.close()
    }

    private fun confirmarCerrarSesion() {
        AlertDialog.Builder(this)
            .setTitle("Cerrar sesión")
            .setMessage("¿Seguro que quieres salir de tu cuenta?")
            .setPositiveButton("Sí, salir") { _, _ ->
                // 1. Si hay grabación en marcha, la paramos
                grabando = false
                handler.removeCallbacks(relojCronometro)

                // 2. Cerramos el Bluetooth si estaba conectado
                bluetoothGatt?.close()
                bluetoothGatt = null

                // 3. Borramos el Token JWT y los datos de usuario del móvil
                SessionManager(this).cerrarSesion()

                // 4. Volvemos al Login limpiando el historial de pantallas
                val intent = Intent(this, LoginActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                startActivity(intent)
                finish()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
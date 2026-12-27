package com.example.trackifyandroidstudio

import android.annotation.SuppressLint
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/**
 * Vincular un dispositivo Trackify a una moto:
 * 1. busca por Bluetooth los dispositivos "Trackify-XXXXXX" cercanos;
 * 2. el usuario elige el suyo y escribe su PIN;
 * 3. el servidor comprueba el PIN y lo asocia a la cuenta y a la moto;
 * 4. el móvil se empareja con el dispositivo (enlace BLE cifrado con ese mismo PIN).
 */
@SuppressLint("MissingPermission")
class VincularDispositivoActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_MOTO_ID = "extra_moto_id"
        private const val EXTRA_MOTO_NOMBRE = "extra_moto_nombre"
        private const val DURACION_BUSQUEDA_MS = 12_000L

        fun intent(context: Context, motoId: Long, motoNombre: String): Intent =
            Intent(context, VincularDispositivoActivity::class.java)
                .putExtra(EXTRA_MOTO_ID, motoId)
                .putExtra(EXTRA_MOTO_NOMBRE, motoNombre)
    }

    private data class Encontrado(val serie: String, val device: BluetoothDevice, var rssi: Int)

    private var motoId = 0L
    private lateinit var rootView: View
    private lateinit var progress: LinearProgressIndicator
    private lateinit var tvEstadoBusqueda: TextView
    private lateinit var contenedor: LinearLayout
    private lateinit var tvSinDispositivos: TextView
    private lateinit var btnBuscarDeNuevo: MaterialButton

    private val handler = Handler(Looper.getMainLooper())
    private val encontrados = linkedMapOf<String, Encontrado>()
    private var callbackEscaneo: ScanCallback? = null
    private var vinculando = false

    private val pedirPermisos = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (ConexionBle.tienePermisos(this)) empezarBusqueda()
        else mostrarSinResultados("Sin permiso de Bluetooth no se pueden buscar dispositivos.")
    }

    private val activarBluetooth = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (adaptador()?.isEnabled == true) empezarBusqueda()
        else mostrarSinResultados("Activa el Bluetooth para buscar tu dispositivo.")
    }

    private val finBusqueda = Runnable { detenerBusqueda() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_vincular_dispositivo)

        motoId = intent.getLongExtra(EXTRA_MOTO_ID, 0L)
        if (motoId == 0L) {
            finish()
            return
        }

        rootView = findViewById(R.id.rootVincular)
        prepararPantalla(findViewById(R.id.contenidoPantalla))
        findViewById<TextView>(R.id.tvVincularMoto).text =
            "Para ${intent.getStringExtra(EXTRA_MOTO_NOMBRE).orEmpty()}. Enciende el Trackify y deja el móvil cerca."

        progress = findViewById(R.id.progressVincular)
        tvEstadoBusqueda = findViewById(R.id.tvEstadoBusqueda)
        contenedor = findViewById(R.id.contenedorDispositivos)
        tvSinDispositivos = findViewById(R.id.tvSinDispositivos)
        btnBuscarDeNuevo = findViewById(R.id.btnBuscarDeNuevo)
        btnBuscarDeNuevo.setOnClickListener { empezarBusqueda() }

        empezarBusqueda()
    }

    override fun onPause() {
        super.onPause()
        if (callbackEscaneo != null) detenerBusqueda()
    }

    private fun adaptador(): BluetoothAdapter? =
        (getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter

    // ---------- Búsqueda ----------

    private fun empezarBusqueda() {
        if (!ConexionBle.tienePermisos(this)) {
            pedirPermisos.launch(ConexionBle.permisos)
            return
        }
        val adapter = adaptador()
        if (adapter == null) {
            mostrarSinResultados("Este móvil no tiene Bluetooth.")
            return
        }
        if (!adapter.isEnabled) {
            activarBluetooth.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            return
        }
        if (ConexionBle.faltaUbicacionActiva(this)) {
            mostrarSinResultados("Activa la ubicación del móvil para buscar tu dispositivo.")
            Snackbar.make(rootView, "La ubicación está apagada", Snackbar.LENGTH_LONG)
                .setAction("Activar") { startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }
                .show()
            return
        }
        val scanner = adapter.bluetoothLeScanner ?: run {
            mostrarSinResultados("No se pudo buscar. Espera unos segundos y vuelve a intentarlo.")
            return
        }

        // Si la app estaba conectada a otro Trackify, ese no se anuncia: no pasa nada, se buscan los demás
        encontrados.clear()
        pintarLista()
        progress.visibility = View.VISIBLE
        tvEstadoBusqueda.text = "Buscando cerca…"
        tvSinDispositivos.text = "Puede tardar unos segundos."
        tvSinDispositivos.visibility = View.VISIBLE
        btnBuscarDeNuevo.visibility = View.GONE

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val nombre = result.scanRecord?.deviceName ?: result.device.name
                val serie = ConexionBle.serieDeNombre(nombre) ?: return
                handler.post {
                    if (callbackEscaneo !== this) return@post
                    val previo = encontrados[serie]
                    if (previo == null) {
                        encontrados[serie] = Encontrado(serie, result.device, result.rssi)
                        pintarLista()
                    } else {
                        previo.rssi = result.rssi
                    }
                }
            }

            override fun onScanFailed(errorCode: Int) {
                handler.post {
                    if (callbackEscaneo !== this) return@post
                    callbackEscaneo = null
                    progress.visibility = View.GONE
                    mostrarSinResultados("No se pudo buscar. Espera unos segundos y vuelve a intentarlo.")
                }
            }
        }
        callbackEscaneo = callback
        val ajustes = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        scanner.startScan(null, ajustes, callback)
        handler.postDelayed(finBusqueda, DURACION_BUSQUEDA_MS)
    }

    private fun detenerBusqueda() {
        handler.removeCallbacks(finBusqueda)
        val callback = callbackEscaneo ?: return
        callbackEscaneo = null
        try {
            adaptador()?.bluetoothLeScanner?.stopScan(callback)
        } catch (_: Exception) {
            // Bluetooth apagándose: el escaneo ya está parado
        }
        progress.visibility = if (vinculando) View.VISIBLE else View.GONE
        tvEstadoBusqueda.text = "Dispositivos cerca"
        btnBuscarDeNuevo.visibility = View.VISIBLE
        if (encontrados.isEmpty()) {
            mostrarSinResultados("No se ha encontrado ningún dispositivo Trackify. Comprueba que está encendido y cerca del móvil.")
        }
    }

    private fun mostrarSinResultados(texto: String) {
        progress.visibility = View.GONE
        tvSinDispositivos.text = texto
        tvSinDispositivos.visibility = View.VISIBLE
        btnBuscarDeNuevo.visibility = View.VISIBLE
    }

    private fun pintarLista() {
        contenedor.removeAllViews()
        tvSinDispositivos.visibility = if (encontrados.isEmpty()) View.VISIBLE else View.GONE
        val propios = SessionManager(this).obtenerDispositivos()
        encontrados.values.forEach { contenedor.addView(filaDispositivo(it, it.serie in propios)) }
    }

    private fun filaDispositivo(e: Encontrado, yaEsMio: Boolean): View {
        val fila = layoutInflater.inflate(R.layout.item_dispositivo, contenedor, false)
        fila.findViewById<TextView>(R.id.tvDispositivoNombre).text = ConexionBle.nombreBle(e.serie)
        fila.findViewById<TextView>(R.id.tvDispositivoDetalle).text =
            if (yaEsMio) "Ya está en tu cuenta. Toca para pasarlo a esta moto" else senal(e.rssi)
        fila.setOnClickListener { pedirPin(e) }
        return fila
    }

    private fun senal(rssi: Int) = when {
        rssi >= -60 -> "Muy cerca"
        rssi >= -80 -> "Cerca"
        else -> "Señal débil, acércate al dispositivo"
    }

    // ---------- PIN y vinculación ----------

    private fun pedirPin(e: Encontrado) {
        if (vinculando) return
        detenerBusqueda()

        val d = resources.displayMetrics.density
        val contenedorDialogo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * d).toInt(), (8 * d).toInt(), (20 * d).toInt(), 0)
        }
        val tilPin = TextInputLayout(this, null, com.google.android.material.R.attr.textInputOutlinedStyle).apply {
            hint = "PIN de 6 cifras"
            helperText = "Viene con el dispositivo"
        }
        val etPin = TextInputEditText(tilPin.context).apply {
            val letra = typeface
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            typeface = letra // Android pone letra de máquina de escribir en los campos de contraseña
            filters = arrayOf(InputFilter.LengthFilter(6))
        }
        tilPin.addView(etPin)
        contenedorDialogo.addView(tilPin)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Vincular ${ConexionBle.nombreBle(e.serie)}")
            .setView(contenedorDialogo)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Vincular", null)
            .create()
        dialog.setOnShowListener {
            val boton = dialog.getButton(DialogInterface.BUTTON_POSITIVE)
            boton.setOnClickListener {
                val pin = etPin.text?.toString()?.trim().orEmpty()
                if (!pin.matches(Regex("\\d{6}"))) {
                    tilPin.error = "El PIN tiene 6 cifras"
                    return@setOnClickListener
                }
                tilPin.error = null
                boton.isEnabled = false
                vincular(e, pin, dialog, tilPin) { boton.isEnabled = true }
            }
        }
        dialog.show()
    }

    private fun vincular(
        e: Encontrado,
        pin: String,
        dialog: androidx.appcompat.app.AlertDialog,
        tilPin: TextInputLayout,
        alFallar: () -> Unit
    ) {
        val token = SessionManager(this).obtenerToken() ?: return
        vinculando = true
        progress.visibility = View.VISIBLE
        RetrofitClient.api.vincularDispositivo("Bearer $token", VincularRequest(e.serie, pin, motoId))
            .enqueue(object : Callback<DispositivoResponse> {
                override fun onResponse(call: Call<DispositivoResponse>, response: Response<DispositivoResponse>) {
                    if (isFinishing || isDestroyed) return
                    vinculando = false
                    progress.visibility = View.GONE
                    if (response.isSuccessful) {
                        dialog.dismiss()
                        terminar(e, pin)
                        return
                    }
                    alFallar()
                    val mensaje = response.mensajeError()
                    when (response.code()) {
                        // PIN incorrecto o dispositivo de otra persona: error en el propio campo
                        403, 409 -> tilPin.error = mensaje ?: "No se pudo vincular"
                        404 -> tilPin.error = mensaje ?: "Este dispositivo no está registrado en Trackify"
                        else -> tilPin.error = mensaje ?: "No se pudo vincular (${response.code()})"
                    }
                }

                override fun onFailure(call: Call<DispositivoResponse>, t: Throwable) {
                    if (isFinishing || isDestroyed) return
                    vinculando = false
                    progress.visibility = View.GONE
                    alFallar()
                    tilPin.error = "No se pudo conectar con el servidor. Revisa tu conexión."
                }
            })
    }

    private fun terminar(e: Encontrado, pin: String) {
        SessionManager(this).añadirDispositivo(e.serie)
        Calibrados.quitar(this, e.serie) // en esta moto va montado de otra forma
        // Emparejar ahora con el PIN: así la conexión desde Grabar ya va cifrada y sin preguntar
        try {
            DispositivosBle.emparejar(this, e.device, pin)
        } catch (_: Exception) {
            // Si falla, Android pedirá el PIN la primera vez que se conecte
        }
        setResult(
            Activity.RESULT_OK,
            Intent().putExtra(MotoDetalleActivity.EXTRA_MENSAJE, "${ConexionBle.nombreBle(e.serie)} vinculado")
        )
        Snackbar.make(rootView, "Dispositivo vinculado", Snackbar.LENGTH_SHORT).show()
        finish()
    }
}

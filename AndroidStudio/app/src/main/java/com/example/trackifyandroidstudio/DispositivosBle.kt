package com.example.trackifyandroidstudio

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/**
 * Gestión de los dispositivos Trackify de la cuenta, aparte de la conexión en sí (ConexionBle):
 * - mantener al día la lista local de dispositivos propios (para conectar solo a ellos, incluso sin red);
 * - emparejar (bond) el dispositivo con su PIN para que el enlace BLE vaya cifrado;
 * - olvidar el emparejamiento al desvincularlo.
 */
@SuppressLint("MissingPermission")
object DispositivosBle {

    private const val ESPERA_EMPAREJADO_MS = 60_000L
    private val handler = Handler(Looper.getMainLooper())

    /** Pide al servidor los dispositivos de la cuenta y guarda sus series en local. Sin red, se queda la lista anterior. */
    fun sincronizar(context: Context) {
        val appContext = context.applicationContext
        val sesion = SessionManager(appContext)
        val token = sesion.obtenerToken() ?: return
        RetrofitClient.api.obtenerDispositivos("Bearer $token").enqueue(object : Callback<List<DispositivoResponse>> {
            override fun onResponse(call: Call<List<DispositivoResponse>>, response: Response<List<DispositivoResponse>>) {
                val lista = response.body() ?: return
                if (response.isSuccessful) sesion.guardarDispositivos(lista.map { it.serie }.toSet())
            }

            override fun onFailure(call: Call<List<DispositivoResponse>>, t: Throwable) {
                // Sin conexión: se sigue con la lista guardada
            }
        })
    }

    /**
     * Empareja el móvil con el dispositivo usando su PIN. Android pide el PIN al emparejar
     * (el firmware usa BLESecurity con PIN estático): se intenta rellenar solo y, si el móvil
     * no lo permite, el usuario lo verá en el diálogo del sistema.
     */
    fun emparejar(context: Context, device: BluetoothDevice, pin: String) {
        if (device.bondState == BluetoothDevice.BOND_BONDED) return
        val appContext = context.applicationContext

        val receptor = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val delIntent = dispositivoDe(intent) ?: return
                if (delIntent.address != device.address) return
                when (intent.action) {
                    BluetoothDevice.ACTION_PAIRING_REQUEST -> try {
                        delIntent.setPin(pin.toByteArray())
                    } catch (_: Exception) {
                        // Algunos móviles no dejan: el usuario escribe el PIN en el diálogo del sistema
                    }
                    BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                        val estado = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)
                        if (estado == BluetoothDevice.BOND_BONDED || estado == BluetoothDevice.BOND_NONE) dejarDeEscuchar(appContext, this)
                    }
                }
            }
        }
        val filtro = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_PAIRING_REQUEST)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            priority = IntentFilter.SYSTEM_HIGH_PRIORITY - 1
        }
        ContextCompat.registerReceiver(appContext, receptor, filtro, ContextCompat.RECEIVER_EXPORTED)
        handler.postDelayed({ dejarDeEscuchar(appContext, receptor) }, ESPERA_EMPAREJADO_MS)

        device.createBond()
    }

    /** Borra el emparejamiento con ese dispositivo (si lo hay). Android no lo expone, así que va por reflexión. */
    fun olvidar(context: Context, serie: String) {
        try {
            val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter ?: return
            if (!ConexionBle.tienePermisos(context)) return
            adapter.bondedDevices
                ?.filter { it.name == ConexionBle.nombreBle(serie) }
                ?.forEach { it.javaClass.getMethod("removeBond").invoke(it) }
        } catch (_: Exception) {
            // Si no se puede, queda emparejado en Ajustes de Bluetooth; no afecta a la cuenta
        }
    }

    private fun dejarDeEscuchar(context: Context, receptor: BroadcastReceiver) {
        try {
            context.unregisterReceiver(receptor)
        } catch (_: IllegalArgumentException) {
            // Ya estaba quitado
        }
    }

    private fun dispositivoDe(intent: Intent): BluetoothDevice? =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
}

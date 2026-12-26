package com.example.trackifyandroidstudio

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.result.ActivityResultCaller
import androidx.activity.result.contract.ActivityResultContracts

/**
 * Conectar con el dispositivo desde una pantalla: permisos, Bluetooth, ubicación (Android 11 o inferior)
 * y el pop up que cuenta cómo va. Se crea con la pantalla, porque registra sus peticiones de permisos;
 * ella le pasa los cambios de estado con [pintar].
 */
class ConectorDispositivo(
    pantalla: ActivityResultCaller,
    private val contexto: () -> Context?,
    private val avisar: (texto: String, accion: String?, alPulsar: (() -> Unit)?) -> Unit,
    private val alCancelar: () -> Unit = {}
) {
    private var serie: String? = null
    private var dialogo: DialogoConexion? = null

    // Los permisos se piden en contexto: al ir a conectar, no al abrir la app
    private val pedirPermisos = pantalla.registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { resultado ->
        if (resultado.values.all { it }) conectar(serie)
        else rendirse("Trackify necesita permiso de Bluetooth para conectar con el dispositivo")
    }

    private val activarBluetooth = pantalla.registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK) conectar(serie)
        else rendirse("Activa el Bluetooth para conectar con el dispositivo")
    }

    /** Con [serie], solo a ese dispositivo; sin ella, al primero de la cuenta que se vea. */
    fun conectar(serie: String? = null) {
        this.serie = serie
        val ctx = contexto() ?: return
        if (!ConexionBle.tienePermisos(ctx)) {
            pedirPermisos.launch(ConexionBle.permisos)
            return
        }
        val adapter = (ctx.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        if (adapter == null) {
            rendirse("Este móvil no tiene Bluetooth")
            return
        }
        if (!adapter.isEnabled) {
            activarBluetooth.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            return
        }
        if (ConexionBle.faltaUbicacionActiva(ctx)) {
            rendirse("Activa la ubicación del móvil para buscar tu Trackify", "Activar") {
                ctx.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
            return
        }
        ConexionBle.conectar(serie)
        if (!GrabacionRuta.grabando) mostrarDialogo(ctx)
    }

    fun pintar(estado: ConexionBle.Estado) {
        dialogo?.pintar(estado)
    }

    fun cerrar() {
        dialogo?.cerrar()
        dialogo = null
    }

    /** No se puede seguir: fuera el pop up, si estaba de un intento anterior, y se dice por qué. */
    private fun rendirse(texto: String, accion: String? = null, alPulsar: (() -> Unit)? = null) {
        cerrar()
        alCancelar()
        avisar(texto, accion, alPulsar)
    }

    /** Si ya está abierto, al reintentar, se repinta solo. */
    private fun mostrarDialogo(ctx: Context) {
        if (dialogo?.abierto == true) return
        dialogo = DialogoConexion(
            ctx,
            alReintentar = { conectar(serie) },
            // Cancelar la búsqueda o cerrar el error: se queda sin conectar
            alCerrar = {
                alCancelar()
                ConexionBle.desconectar()
            }
        ).also { it.mostrar(ConexionBle.estado) }
    }
}

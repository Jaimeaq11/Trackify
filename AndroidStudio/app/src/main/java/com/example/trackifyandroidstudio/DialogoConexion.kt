package com.example.trackifyandroidstudio

import android.content.Context
import com.example.trackifyandroidstudio.DialogoEspera.Boton

/**
 * Pop up de "Conectar dispositivo": busca y conecta a la vista; al conectar se cierra solo y,
 * si falla, explica el motivo y deja reintentar. Solo antes de salir: en marcha no se tapa nada.
 */
class DialogoConexion(
    context: Context,
    private val alReintentar: () -> Unit,
    private val alCerrar: () -> Unit
) {
    private val dialogo = DialogoEspera(context, R.drawable.ic_bluetooth)

    val abierto: Boolean get() = dialogo.abierto

    fun mostrar(estado: ConexionBle.Estado) = pintarEstado(estado)

    fun pintar(estado: ConexionBle.Estado) {
        if (abierto) pintarEstado(estado)
    }

    fun cerrar() = dialogo.cerrar()

    private fun pintarEstado(estado: ConexionBle.Estado) {
        when (estado) {
            ConexionBle.Estado.CONECTADO -> cerrar()
            ConexionBle.Estado.BUSCANDO -> dialogo.esperando("Buscando tu dispositivo", secundario = salir("Cancelar"))
            ConexionBle.Estado.CONECTANDO -> dialogo.esperando("Conectando", secundario = salir("Cancelar"))
            ConexionBle.Estado.BLUETOOTH_APAGADO ->
                fallo("Bluetooth desactivado", "Actívalo para conectar con tu dispositivo.")
            else -> fallo("No se ha podido conectar", estado.texto)
        }
    }

    private fun fallo(titulo: String, motivo: String) =
        dialogo.fallo(titulo, motivo, Boton("Reintentar", alReintentar), salir("Cerrar"))

    private fun salir(texto: String) = Boton(texto) {
        cerrar()
        alCerrar()
    }
}

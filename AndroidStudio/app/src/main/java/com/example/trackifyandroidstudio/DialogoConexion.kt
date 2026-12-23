package com.example.trackifyandroidstudio

import android.content.Context
import android.content.DialogInterface
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Pop up de "Conectar dispositivo": busca y conecta a la vista; al conectar se cierra solo y,
 * si falla, explica el motivo y deja reintentar. Solo antes de salir: en marcha no se tapa nada.
 */
class DialogoConexion(
    context: Context,
    private val alReintentar: () -> Unit,
    private val alCerrar: () -> Unit
) {
    private val contenido: View = LayoutInflater.from(context).inflate(R.layout.dialogo_conexion, null)
    private val tvTitulo: TextView = contenido.findViewById(R.id.tvConexionTitulo)
    private val tvTexto: TextView = contenido.findViewById(R.id.tvConexionTexto)
    private val puntos = PuntosAnimados(tvTitulo)

    private val dialogo: AlertDialog = MaterialAlertDialogBuilder(context)
        .setView(contenido)
        .setPositiveButton("Reintentar", null)
        .setNegativeButton("Cancelar", null)
        .setOnCancelListener { alCerrar() }
        .create()
        .apply { setCanceledOnTouchOutside(false) }

    val abierto: Boolean get() = dialogo.isShowing

    fun mostrar(estado: ConexionBle.Estado) {
        dialogo.show()
        // Se pone después de show() para que Reintentar no cierre el pop up
        dialogo.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener { alReintentar() }
        dialogo.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener {
            cerrar()
            alCerrar()
        }
        pintar(estado)
    }

    fun pintar(estado: ConexionBle.Estado) {
        if (!abierto) return
        when (estado) {
            ConexionBle.Estado.CONECTADO -> cerrar()
            ConexionBle.Estado.BUSCANDO -> buscando("Buscando tu dispositivo")
            ConexionBle.Estado.CONECTANDO -> buscando("Conectando")
            ConexionBle.Estado.BLUETOOTH_APAGADO ->
                fallo("Bluetooth desactivado", "Actívalo para conectar con tu dispositivo.")
            else -> fallo("No se ha podido conectar", estado.texto)
        }
    }

    fun cerrar() {
        puntos.parar()
        dialogo.dismiss()
    }

    private fun buscando(titulo: String) {
        puntos.mostrar(titulo)
        tvTexto.visibility = View.GONE
        botones(fallo = false)
    }

    private fun fallo(titulo: String, motivo: String) {
        puntos.parar()
        tvTitulo.text = titulo
        tvTexto.text = motivo
        tvTexto.visibility = View.VISIBLE
        botones(fallo = true)
    }

    private fun botones(fallo: Boolean) {
        dialogo.getButton(DialogInterface.BUTTON_POSITIVE).visibility = if (fallo) View.VISIBLE else View.GONE
        dialogo.getButton(DialogInterface.BUTTON_NEGATIVE).text = if (fallo) "Cerrar" else "Cancelar"
    }
}

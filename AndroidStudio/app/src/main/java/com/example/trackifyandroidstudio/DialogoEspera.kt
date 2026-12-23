package com.example.trackifyandroidstudio

import android.content.Context
import android.content.DialogInterface
import android.view.LayoutInflater
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Pop up para cuando hay que esperar a que la app haga algo: qué está pasando, con puntos que se mueven
 * y, si falla, por qué. Nunca en marcha: taparía los datos. La pantalla no se apaga mientras está abierto.
 * [conOndas]: del icono salen ondas mientras se busca algo; al guardar no se busca nada.
 */
class DialogoEspera(context: Context, @DrawableRes icono: Int, private val conOndas: Boolean = true) {

    class Boton(val texto: String, val alPulsar: () -> Unit)

    private val contenido: View = LayoutInflater.from(context).inflate(R.layout.dialogo_espera, null)
    private val tvTitulo: TextView = contenido.findViewById(R.id.tvEsperaTitulo)
    private val tvTexto: TextView = contenido.findViewById(R.id.tvEsperaTexto)
    private val ondas: OndasView = contenido.findViewById(R.id.ondasEspera)
    private val puntos = PuntosAnimados(tvTitulo)
    private var alCancelar: (() -> Unit)? = null

    private val dialogo: AlertDialog = MaterialAlertDialogBuilder(context)
        .setView(contenido)
        // Los botones tienen que existir antes de show(); su texto y su acción los pone cada estado
        .setPositiveButton(" ", null)
        .setNegativeButton(" ", null)
        .setOnCancelListener {
            parar()
            alCancelar?.invoke()
        }
        .create()
        .apply { setCanceledOnTouchOutside(false) }

    init {
        contenido.findViewById<ImageView>(R.id.ivEspera).setImageResource(icono)
        contenido.keepScreenOn = true
    }

    val abierto: Boolean get() = dialogo.isShowing

    /** [secundario] es también lo que hace el botón atrás; sin él no se puede cerrar. */
    fun esperando(titulo: String, texto: String? = null, principal: Boton? = null, secundario: Boton? = null) {
        abrir(principal, secundario)
        puntos.mostrar(titulo)
        ondas.mover(conOndas)
        ponerTexto(texto)
    }

    fun fallo(titulo: String, motivo: String, principal: Boton? = null, secundario: Boton? = null) {
        abrir(principal, secundario)
        parar()
        tvTitulo.text = titulo
        ponerTexto(motivo)
    }

    fun cerrar() {
        parar()
        dialogo.dismiss()
    }

    private fun parar() {
        puntos.parar()
        ondas.mover(false)
    }

    private fun abrir(principal: Boton?, secundario: Boton?) {
        if (!abierto) dialogo.show()
        alCancelar = secundario?.alPulsar
        dialogo.setCancelable(secundario != null)
        // Después de show(), para que pulsar un botón no cierre el pop up por su cuenta
        pintarBoton(DialogInterface.BUTTON_POSITIVE, principal)
        pintarBoton(DialogInterface.BUTTON_NEGATIVE, secundario)
    }

    private fun pintarBoton(cual: Int, boton: Boton?) {
        dialogo.getButton(cual).apply {
            visibility = if (boton == null) View.GONE else View.VISIBLE
            text = boton?.texto
            setOnClickListener { boton?.alPulsar?.invoke() }
        }
    }

    private fun ponerTexto(texto: String?) {
        tvTexto.text = texto
        tvTexto.visibility = if (texto == null) View.GONE else View.VISIBLE
    }
}

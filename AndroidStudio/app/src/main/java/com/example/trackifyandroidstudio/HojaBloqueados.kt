package com.example.trackifyandroidstudio

import android.app.Activity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import com.google.android.material.bottomsheet.BottomSheetDialog

/** A quién ha bloqueado, con la opción de desbloquear (Ajustes › Comunidad). */
class HojaBloqueados(private val pantalla: Activity) {

    private val hoja = BottomSheetDialog(pantalla)
    private val vista = pantalla.layoutInflater.inflate(R.layout.hoja_bloqueados, null)
    private val lista: LinearLayout = vista.findViewById(R.id.listaBloqueados)
    private val tvEstado: TextView = vista.findViewById(R.id.tvEstadoBloqueados)

    fun abrir() {
        decir("Cargando…")
        hoja.setContentView(vista)
        hoja.show()
        RetrofitClient.comunidad.bloqueados().responder(pantalla, alFallar = ::decir) { pintar(it.orEmpty()) }
    }

    private fun decir(texto: String?) {
        tvEstado.text = texto
        tvEstado.isVisible = texto != null
    }

    private fun pintar(personas: List<Motero>) {
        decir(if (personas.isEmpty()) "No has bloqueado a nadie." else null)
        lista.removeAllViews()
        personas.forEach { persona ->
            val fila = pantalla.layoutInflater.inflate(R.layout.item_bloqueado, lista, false)
            fila.findViewById<TextView>(R.id.tvBloqueadoNombre).text = persona.nombre ?: persona.nombreUsuario
            fila.findViewById<TextView>(R.id.tvBloqueadoUsuario).text = "@${persona.nombreUsuario}"
            fila.findViewById<View>(R.id.btnDesbloquear).apply {
                contentDescription = "Desbloquear a ${persona.nombreUsuario}"
                setOnClickListener {
                    isEnabled = false
                    RetrofitClient.comunidad.desbloquear(persona.nombreUsuario).responder(pantalla, alFallar = { motivo ->
                        isEnabled = true
                        decir(motivo)
                    }) {
                        Comunidad.feedViejo = true
                        pintar(personas - persona)
                    }
                }
            }
            lista.addView(fila)
        }
    }
}

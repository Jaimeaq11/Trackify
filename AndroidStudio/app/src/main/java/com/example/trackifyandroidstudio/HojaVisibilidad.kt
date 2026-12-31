package com.example.trackifyandroidstudio

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.materialswitch.MaterialSwitch

/** Quién ve una ruta. Vale al tocar y no se cierra sola: debajo está la inclinación. */
class HojaVisibilidad(
    private val context: Context,
    inicial: Visibilidad,
    private val cuentaPublica: Boolean,
    private val conEnlaceAAjustes: Boolean,
    /** False si ahora no puede publicar (normas nuevas sin aceptar): solo se puede quitar. */
    private val puedePublicar: Boolean = true,
    private val alElegir: (Visibilidad) -> Unit
) {
    private val hoja = BottomSheetDialog(context)
    private val vista = LayoutInflater.from(context).inflate(R.layout.hoja_visibilidad, null)
    private var elegida = inicial

    fun abrir() {
        vista.findViewById<TextView>(R.id.tvOpcionPublicar).text = Visibilidad(true, true).texto(cuentaPublica)
        vista.findViewById<TextView>(R.id.tvOpcionPublicarDetalle).text =
            if (cuentaPublica) "La verá cualquiera de la comunidad" else "La verán quienes te siguen"
        vista.findViewById<View>(R.id.opcionPublicar).setOnClickListener { elegir(elegida.copy(publicar = true)) }
        vista.findViewById<View>(R.id.opcionSoloYo).setOnClickListener { elegir(elegida.copy(publicar = false)) }
        vista.findViewById<View>(R.id.filaEnsenarInclinacion).setOnClickListener {
            elegir(elegida.copy(ensenarInclinacion = !elegida.ensenarInclinacion))
        }
        vista.findViewById<View>(R.id.filaPorDefecto).apply {
            isVisible = conEnlaceAAjustes
            setOnClickListener {
                hoja.dismiss()
                context.startActivity(Intent(context, AjustesComunidadActivity::class.java))
            }
        }
        pintar()
        hoja.setContentView(vista)
        hoja.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        hoja.behavior.skipCollapsed = true
        hoja.show()
    }

    private fun elegir(v: Visibilidad) {
        elegida = v
        pintar()
        alElegir(v)
    }

    private fun pintar() {
        marcar(R.id.opcionPublicar, R.id.ivOpcionPublicar, elegida.publicar)
        marcar(R.id.opcionSoloYo, R.id.ivOpcionSoloYo, !elegida.publicar)
        vista.findViewById<View>(R.id.filaEnsenarInclinacion).isVisible = elegida.publicar && puedePublicar
        vista.findViewById<MaterialSwitch>(R.id.switchEnsenarInclinacion).isChecked = elegida.ensenarInclinacion
    }

    private fun marcar(opcion: Int, visto: Int, si: Boolean) {
        vista.findViewById<View>(opcion).isSelected = si
        vista.findViewById<View>(visto).isInvisible = !si
    }
}

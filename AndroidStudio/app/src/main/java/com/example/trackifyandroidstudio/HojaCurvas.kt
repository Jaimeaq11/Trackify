package com.example.trackifyandroidstudio

import android.content.Context
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButtonToggleGroup

/** Todas las curvas de una ruta. Al tocar una se cierra y [alElegir] la enseña en la gráfica y en el mapa. */
class HojaCurvas(
    context: Context,
    private val curvas: List<Curva>,
    private val alElegir: (Curva) -> Unit
) {
    private val hoja = BottomSheetDialog(context)
    private val vista = LayoutInflater.from(context).inflate(R.layout.hoja_curvas, null)
    private val lista: RecyclerView = vista.findViewById(R.id.listaCurvas)

    fun abrir() {
        lista.layoutManager = LinearLayoutManager(lista.context)
        lista.adapter = Adaptador(curvas)
        vista.findViewById<MaterialButtonToggleGroup>(R.id.selectorOrden).addOnButtonCheckedListener { _, id, marcado ->
            if (marcado) {
                lista.adapter = Adaptador(if (id == R.id.btnMasInclinadas) curvas.sortedByDescending { it.grados } else curvas)
            }
        }
        hoja.setContentView(vista)
        hoja.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        hoja.behavior.skipCollapsed = true
        hoja.show()
    }

    private inner class Adaptador(private val curvas: List<Curva>) : RecyclerView.Adapter<Fila>() {
        override fun getItemCount() = curvas.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Fila(LayoutInflater.from(parent.context).inflate(R.layout.item_curva, parent, false))

        override fun onBindViewHolder(fila: Fila, position: Int) {
            val curva = curvas[position]
            fila.color.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(fila.itemView.context, MapaRutaHelper.colorPorTumbada(curva.grados))
            )
            fila.grados.text = curva.texto
            fila.velocidad.text = Formato.velocidad(curva.velocidad)
            fila.km.text = "km ${Formato.numero(curva.km)}"
            fila.itemView.contentDescription = "Curva a la ${if (curva.izquierda) "izquierda" else "derecha"}, " +
                "${Formato.gradosEnteros(curva.grados)}, a ${fila.velocidad.text}, en el kilómetro ${Formato.numero(curva.km)}"
            fila.itemView.setOnClickListener {
                hoja.dismiss()
                alElegir(curva)
            }
        }
    }

    private class Fila(vista: View) : RecyclerView.ViewHolder(vista) {
        val color: View = vista.findViewById(R.id.puntoCurva)
        val grados: TextView = vista.findViewById(R.id.tvCurvaGrados)
        val velocidad: TextView = vista.findViewById(R.id.tvCurvaVelocidad)
        val km: TextView = vista.findViewById(R.id.tvCurvaKm)
    }
}

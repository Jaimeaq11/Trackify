package com.example.trackifyandroidstudio

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog

/** Todas las curvas de una ruta, de la más inclinada a la menos. Al tocar una se cierra y [alElegir] la enseña en el mapa grande. */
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
        lista.adapter = Adaptador(curvas.sortedByDescending { it.grados })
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
            fila.itemView.pintarCurva(curva) {
                hoja.dismiss()
                alElegir(curva)
            }
        }
    }

    private class Fila(vista: View) : RecyclerView.ViewHolder(vista)
}

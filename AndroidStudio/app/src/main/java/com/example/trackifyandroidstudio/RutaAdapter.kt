package com.example.trackifyandroidstudio

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class RutaAdapter(
    private val rutas: List<RutaResponse>,
    animarEntrada: Boolean = false,
    private val onRutaClick: (RutaResponse) -> Unit
) : RecyclerView.Adapter<RutaAdapter.RutaViewHolder>() {

    // Solo las tarjetas que se ven al abrir entran escalonadas; al hacer scroll aparecen normal
    private var posicionesPorAnimar = if (animarEntrada) 8 else 0

    class RutaViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvNombre: TextView = view.findViewById(R.id.tvItemNombre)
        val tvFecha: TextView = view.findViewById(R.id.tvItemFecha)
        val tvResumen: TextView = view.findViewById(R.id.tvItemResumen)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RutaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_ruta, parent, false)
        Animaciones.efectoPulsacion(view)
        return RutaViewHolder(view)
    }

    override fun onBindViewHolder(holder: RutaViewHolder, position: Int) {
        val ruta = rutas[position]

        holder.tvNombre.text = ruta.nombre
        // Fecha y, si la tiene, la moto: "6 dic 2026 · La Roja"
        holder.tvFecha.text = listOfNotNull(Formato.fecha(ruta.fecha), ruta.motoNombre?.takeIf { it.isNotBlank() })
            .joinToString(" · ")
        holder.tvResumen.text = listOf(
            Formato.distancia(ruta.distanciaKm),
            Formato.duracion(ruta.duracionSegundos),
            Formato.inclinacion(ruta.inclinacionMaxima)
        ).joinToString(" · ")

        holder.itemView.setOnClickListener {
            onRutaClick(ruta)
        }

        if (position < posicionesPorAnimar) {
            Animaciones.entradaEscalonada(listOf(holder.itemView), retrasoInicial = position * 50L)
        } else {
            posicionesPorAnimar = 0
        }
    }

    override fun getItemCount(): Int = rutas.size
}
package com.example.trackifyandroidstudio

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.util.Locale

class RutaAdapter(private val rutas: List<RutaResponse>) :
    RecyclerView.Adapter<RutaAdapter.RutaViewHolder>() {

    class RutaViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvNombre: TextView = view.findViewById(R.id.tvItemNombre)
        val tvFecha: TextView = view.findViewById(R.id.tvItemFecha)
        val tvMetricas: TextView = view.findViewById(R.id.tvItemMetricas)
        val tvDistanciaTiempo: TextView = view.findViewById(R.id.tvItemDistanciaTiempo)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RutaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_ruta, parent, false)
        return RutaViewHolder(view)
    }

    override fun onBindViewHolder(holder: RutaViewHolder, position: Int) {
        val ruta = rutas[position]
        holder.tvNombre.text = ruta.nombre
        holder.tvFecha.text = ruta.fecha
        holder.tvMetricas.text = "Tumbada máx: ${ruta.inclinacionMaxima}°  |  Vel. máx: ${ruta.velocidadMaxima} km/h"

        val mins = ruta.duracionSegundos / 60
        val secs = ruta.duracionSegundos % 60
        val tiempoTexto = String.format(Locale.getDefault(), "%02d:%02d", mins, secs)
        holder.tvDistanciaTiempo.text = "Distancia: ${ruta.distanciaKm} km  |  Duración: $tiempoTexto"
    }

    override fun getItemCount(): Int = rutas.size
}
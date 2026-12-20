package com.example.trackifyandroidstudio

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import coil.load

class RutaAdapter(
    private val rutas: List<RutaResponse>,
    animarEntrada: Boolean = false,
    private val onRutaClick: (RutaResponse) -> Unit
) : RecyclerView.Adapter<RutaAdapter.RutaViewHolder>() {

    // Solo las filas que se ven al abrir entran escalonadas; al hacer scroll aparecen normal
    private var posicionesPorAnimar = if (animarEntrada) 8 else 0

    class RutaViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val trazada: TrazadaView = view.findViewById(R.id.trazadaItem)
        val tvNombre: TextView = view.findViewById(R.id.tvItemNombre)
        val tvFecha: TextView = view.findViewById(R.id.tvItemFecha)
        val tvResumen: TextView = view.findViewById(R.id.tvItemResumen)
        val layoutFotos: View = view.findViewById(R.id.layoutItemFotos)
        val ivFoto: ImageView = view.findViewById(R.id.ivItemFoto)
        val tvFotosMas: TextView = view.findViewById(R.id.tvItemFotosMas)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        RutaViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_ruta, parent, false))

    override fun onBindViewHolder(holder: RutaViewHolder, position: Int) {
        val ruta = rutas[position]

        holder.trazada.pintar(leerTrazada(ruta.trazada))
        holder.tvNombre.text = ruta.nombre
        holder.tvFecha.text = Formato.fechaCercana(ruta.fecha, ruta.horaInicio)
        holder.tvResumen.text = listOf(
            Formato.distancia(ruta.distanciaKm),
            Formato.duracionCorta(ruta.duracionSegundos),
            Formato.gradosEnteros(ruta.inclinacionMaxima)
        ).joinToString("   ")
        pintarFotos(holder, ruta.fotos.orEmpty())

        holder.itemView.setOnClickListener { onRutaClick(ruta) }

        if (position < posicionesPorAnimar) {
            Animaciones.entradaEscalonada(listOf(holder.itemView), retrasoInicial = position * 50L)
        } else {
            posicionesPorAnimar = 0
        }
    }

    private fun pintarFotos(holder: RutaViewHolder, fotos: List<FotoRutaResponse>) {
        holder.layoutFotos.isVisible = fotos.isNotEmpty()
        holder.layoutFotos.contentDescription = if (fotos.size == 1) "1 foto" else "${fotos.size} fotos"
        // Las filas se reutilizan: load(null) quita la foto de la ruta anterior
        holder.ivFoto.load(fotos.firstOrNull()?.let { it.miniatura ?: it.url }) {
            crossfade(true)
            placeholder(R.drawable.bg_relleno_16)
            error(R.drawable.bg_relleno_16)
        }
        holder.tvFotosMas.isVisible = fotos.size > 1
        holder.tvFotosMas.text = "+${fotos.size - 1}"
    }

    override fun getItemCount(): Int = rutas.size
}

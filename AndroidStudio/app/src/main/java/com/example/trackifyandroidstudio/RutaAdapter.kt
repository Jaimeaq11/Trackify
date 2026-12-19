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

    // Solo las tarjetas que se ven al abrir entran escalonadas; al hacer scroll aparecen normal
    private var posicionesPorAnimar = if (animarEntrada) 8 else 0

    class RutaViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvNombre: TextView = view.findViewById(R.id.tvItemNombre)
        val tvFecha: TextView = view.findViewById(R.id.tvItemFecha)
        val ivOrigen: ImageView = view.findViewById(R.id.ivItemOrigen)
        val tvResumen: TextView = view.findViewById(R.id.tvItemResumen)
        val layoutFotos: View = view.findViewById(R.id.layoutItemFotos)
        val ivFotos: List<ImageView> =
            listOf(R.id.ivItemFoto1, R.id.ivItemFoto2, R.id.ivItemFoto3).map { view.findViewById(it) }
        val tvFotosMas: TextView = view.findViewById(R.id.tvItemFotosMas)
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
        val conMovil = ruta.origen == Origen.MOVIL.name
        holder.ivOrigen.setImageResource(if (conMovil) R.drawable.ic_smartphone else R.drawable.ic_chip)
        holder.ivOrigen.contentDescription = if (conMovil) "Grabada con el móvil" else "Grabada con el dispositivo Trackify"
        // Fecha y, si la tiene, la moto: "6 dic 2026 · La Roja"
        holder.tvFecha.text = listOfNotNull(Formato.fecha(ruta.fecha), ruta.motoNombre?.takeIf { it.isNotBlank() })
            .joinToString(" · ")
        holder.tvResumen.text = listOf(
            Formato.distancia(ruta.distanciaKm),
            Formato.duracion(ruta.duracionSegundos),
            Formato.inclinacion(ruta.inclinacionMaxima)
        ).joinToString(" · ")

        pintarFotos(holder, ruta.fotos.orEmpty())

        holder.itemView.setOnClickListener {
            onRutaClick(ruta)
        }

        if (position < posicionesPorAnimar) {
            Animaciones.entradaEscalonada(listOf(holder.itemView), retrasoInicial = position * 50L)
        } else {
            posicionesPorAnimar = 0
        }
    }

    private fun pintarFotos(holder: RutaViewHolder, fotos: List<FotoRutaResponse>) {
        holder.layoutFotos.isVisible = fotos.isNotEmpty()
        holder.layoutFotos.contentDescription = if (fotos.size == 1) "1 foto" else "${fotos.size} fotos"
        holder.ivFotos.forEachIndexed { i, imagen ->
            val foto = fotos.getOrNull(i)
            imagen.isVisible = foto != null
            // Las tarjetas se reutilizan: load(null) quita la foto de la ruta anterior
            imagen.load(foto?.let { it.miniatura ?: it.url }) {
                crossfade(true)
                placeholder(R.drawable.bg_mini_mas)
                error(R.drawable.bg_mini_mas)
            }
        }
        val mas = fotos.size - holder.ivFotos.size
        holder.tvFotosMas.isVisible = mas > 0
        holder.tvFotosMas.text = "+$mas"
    }

    override fun getItemCount(): Int = rutas.size
}
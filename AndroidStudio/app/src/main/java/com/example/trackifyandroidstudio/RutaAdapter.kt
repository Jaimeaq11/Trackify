package com.example.trackifyandroidstudio

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import coil.load

/**
 * [conMoto]: la moto sale junto a la fecha. Solo hace falta si hay rutas de más de una.
 * [conCandado]: las que no están publicadas llevan candado. Solo para quien está en la comunidad.
 */
class RutaAdapter(
    private val rutas: List<RutaResponse>,
    private val conMoto: Boolean,
    private val conCandado: Boolean,
    private val onRutaClick: (RutaResponse) -> Unit
) : RecyclerView.Adapter<RutaAdapter.RutaViewHolder>() {

    class RutaViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tarjeta: View = view.findViewById(R.id.tarjetaRuta)
        val trazada: TrazadaView = view.findViewById(R.id.trazadaItem)
        val tvNombre: TextView = view.findViewById(R.id.tvItemNombre)
        val ivOrigen: ImageView = view.findViewById(R.id.ivItemOrigen)
        val ivCandado: ImageView = view.findViewById(R.id.ivItemCandado)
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
        val conMovil = ruta.origen == Origen.MOVIL.name
        holder.ivOrigen.setImageResource(if (conMovil) R.drawable.ic_smartphone else R.drawable.ic_chip)
        holder.ivOrigen.contentDescription = if (conMovil) "Grabada con el móvil" else "Grabada con el dispositivo"
        holder.ivCandado.isVisible = ruta.soloLaVesTu(conCandado)
        holder.tvFecha.text = listOfNotNull(
            Formato.fechaCercana(ruta.fecha, ruta.horaInicio),
            ruta.motoNombre?.takeIf { conMoto && it.isNotBlank() }
        ).joinToString(" · ")
        holder.tvResumen.text = listOf(
            Formato.distancia(ruta.distanciaKm),
            Formato.duracionCorta(ruta.duracionSegundos)
        ).joinToString("   ")
        pintarFotos(holder, ruta.fotos.orEmpty())

        holder.tarjeta.setOnClickListener { onRutaClick(ruta) }
    }

    private fun pintarFotos(holder: RutaViewHolder, fotos: List<FotoRutaResponse>) {
        holder.layoutFotos.isVisible = fotos.isNotEmpty()
        holder.layoutFotos.contentDescription = if (fotos.size == 1) "1 foto" else "${fotos.size} fotos"
        // Las filas se reutilizan: load(null) quita la foto de la ruta anterior
        holder.ivFoto.load(fotos.firstOrNull()?.let { it.miniatura ?: it.url }) {
            crossfade(true)
            placeholder(R.drawable.bg_dentro_14)
            error(R.drawable.bg_dentro_14)
        }
        holder.tvFotosMas.isVisible = fotos.size > 1
        holder.tvFotosMas.text = "+${fotos.size - 1}"
    }

    override fun getItemCount(): Int = rutas.size
}

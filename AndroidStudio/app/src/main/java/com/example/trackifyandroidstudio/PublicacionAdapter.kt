package com.example.trackifyandroidstudio

import android.app.Activity
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.google.android.material.button.MaterialButton
import com.google.android.material.snackbar.Snackbar

/** Rellena avatar.xml. La inicial se queda si no hay foto o no se puede cargar. */
fun View.pintarAvatar(nombre: String?, nombreUsuario: String, fotoURL: String?) {
    findViewById<TextView>(R.id.tvAvatarInicial).text = (nombre?.takeIf { it.isNotBlank() } ?: nombreUsuario).trim().take(1).uppercase()
    // Las filas se reutilizan: load(null) quita la foto de la anterior
    findViewById<ImageView>(R.id.ivAvatarFoto).load(fotoURL?.takeIf { it.isNotBlank() }) { crossfade(true) }
}

/** La fila de quien publica (en la tarjeta y en la publicación); al tocarla, su perfil. */
fun View.pintarAutor(autor: Motero, alTocar: (() -> Unit)?) {
    findViewById<View>(R.id.avatarAutor).pintarAvatar(autor.nombre, autor.nombreUsuario, autor.fotoURL)
    findViewById<TextView>(R.id.tvAutorNombre).text = autor.nombre?.takeIf { it.isNotBlank() } ?: autor.nombreUsuario
    findViewById<TextView>(R.id.tvAutorUsuario).text = "@${autor.nombreUsuario}"
    if (alTocar == null) setOnClickListener(null) else setOnClickListener { alTocar() }
    isClickable = alTocar != null
}

fun MaterialButton.pintarMeGusta(publicacion: PublicacionVista) {
    isActivated = publicacion.meGustaAMi
    setIconResource(if (publicacion.meGustaAMi) R.drawable.ic_corazon_lleno else R.drawable.ic_corazon)
    text = if (publicacion.meGusta > 0) "${publicacion.meGusta}" else ""
    iconPadding = if (publicacion.meGusta > 0) (6 * resources.displayMetrics.density).toInt() else 0
    contentDescription = (if (publicacion.meGustaAMi) "Quitar me gusta" else "Me gusta") +
        if (publicacion.meGusta > 0) ", ${publicacion.meGusta}" else ""
}

/** ⋯ de una publicación ajena. */
fun menuPublicacion(pantalla: Activity, boton: View, publicacion: PublicacionVista, avisar: (String) -> Unit, alDenunciar: () -> Unit) {
    PopupMenu(pantalla, boton, Gravity.END).apply {
        menu.add("Denunciar")
        setOnMenuItemClickListener {
            HojaDenuncia(pantalla, "Denunciar esta ruta", { motivo, comentario ->
                NuevaDenuncia(motivo, comentario, publicacionId = publicacion.id)
            }) {
                Comunidad.quitar(publicacion.id)
                avisar("Denuncia enviada. Ya no verás esta ruta.")
                alDenunciar()
            }.abrir()
            true
        }
        show()
    }
}

/**
 * Las rutas publicadas de una lista que se carga por páginas. [cabecera] es la primera fila (el perfil de alguien).
 * [conAutor]: quién publica, que lleva a su perfil, y ⋯. En su propio perfil no salen: para denunciar una ruta, se abre.
 */
class PublicacionAdapter(
    private val cabecera: View?,
    private val conAutor: Boolean,
    private val alLlegarAlFinal: () -> Unit,
    private val alPulsarMas: (View, PublicacionVista) -> Unit,
    private val alPulsarMeGusta: (PublicacionVista) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private companion object {
        const val CABECERA = 0
        const val PUBLICACION = 1
        const val PIE = 2
        /** Solo cambia el corazón: sin volver a cargar la foto. */
        const val ME_GUSTA = "me gusta"
    }

    enum class Pie { NINGUNO, CARGANDO, ERROR }

    private class Fila(vista: View) : RecyclerView.ViewHolder(vista)

    private var publicaciones: List<PublicacionVista> = emptyList()
    private var pie = Pie.NINGUNO
    private val antes = if (cabecera == null) 0 else 1

    fun poner(nuevas: List<PublicacionVista>, nuevoPie: Pie) {
        if (nuevas == publicaciones && nuevoPie == pie) return
        val mismas = nuevoPie == pie && nuevas.map { it.id } == publicaciones.map { it.id }
        val anteriores = publicaciones
        publicaciones = nuevas
        pie = nuevoPie
        if (!mismas) notifyDataSetChanged()
        else nuevas.forEachIndexed { i, nueva ->
            if (nueva != anteriores[i]) notifyItemChanged(antes + i, ME_GUSTA.takeIf { soloCambiaElMeGusta(anteriores[i], nueva) })
        }
    }

    override fun getItemCount() = antes + publicaciones.size + if (pie == Pie.NINGUNO) 0 else 1

    override fun getItemViewType(position: Int) = when {
        position < antes -> CABECERA
        position < antes + publicaciones.size -> PUBLICACION
        else -> PIE
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        if (viewType == CABECERA) {
            (cabecera!!.parent as? ViewGroup)?.removeView(cabecera)
            return Fila(cabecera)
        }
        val layout = if (viewType == PIE) R.layout.item_pie_lista else R.layout.item_publicacion
        val vista = LayoutInflater.from(parent.context).inflate(layout, parent, false)
        if (viewType == PUBLICACION && !conAutor) quitarAutor(vista)
        return Fila(vista)
    }

    private fun quitarAutor(vista: View) {
        val dp = vista.resources.displayMetrics.density
        vista.findViewById<View>(R.id.cabeceraPublicacion).isVisible = false
        vista.findViewById<View>(R.id.zonaPublicacion).updateLayoutParams<ViewGroup.MarginLayoutParams> {
            height = (150 * dp).toInt()
            topMargin = (12 * dp).toInt()
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int, payloads: MutableList<Any>) {
        if (ME_GUSTA in payloads) {
            val publicacion = publicaciones[position - antes]
            pintarBotones(holder.itemView, publicacion)
        } else super.onBindViewHolder(holder, position, payloads)
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) = when (getItemViewType(position)) {
        CABECERA -> Unit
        PIE -> pintarPie(holder.itemView)
        else -> pintarTarjeta(holder.itemView, publicaciones[position - antes])
    }

    private fun pintarPie(vista: View) {
        vista.findViewById<View>(R.id.progresoPie).isVisible = pie == Pie.CARGANDO
        vista.findViewById<View>(R.id.btnPieReintentar).apply {
            isVisible = pie == Pie.ERROR
            setOnClickListener { alLlegarAlFinal() }
        }
        if (pie == Pie.CARGANDO) vista.post(alLlegarAlFinal)
    }

    private fun pintarTarjeta(vista: View, p: PublicacionVista) {
        val contexto = vista.context
        if (conAutor) vista.findViewById<View>(R.id.filaAutor).pintarAutor(p.autor) {
            contexto.startActivity(PerfilMoteroActivity.intent(contexto, p.autor.nombreUsuario))
        }

        val conMapa = tramosPublicos(p.trazada).isNotEmpty()
        vista.findViewById<View>(R.id.zonaPublicacion).isVisible = conMapa || p.fotos.isNotEmpty()
        vista.findViewById<TrazadaView>(R.id.trazadaPublicacion).apply {
            isVisible = conMapa
            pintarLisa(p.trazada)
        }
        vista.findViewById<View>(R.id.zonaFotoPublicacion).apply {
            isVisible = p.fotos.isNotEmpty()
            // Sin recorrido la foto ocupa todo el ancho, sin el hueco que la separa de él
            updateLayoutParams<ViewGroup.MarginLayoutParams> {
                marginStart = if (conMapa) (8 * resources.displayMetrics.density).toInt() else 0
            }
        }
        vista.findViewById<ImageView>(R.id.ivFotoPublicacion).load(p.fotos.firstOrNull()?.url) {
            crossfade(true)
            placeholder(R.drawable.bg_dentro_14)
            error(R.drawable.bg_dentro_14)
        }
        vista.findViewById<TextView>(R.id.tvFotosMasPublicacion).apply {
            isVisible = p.fotos.size > 1
            text = "+${p.fotos.size - 1}"
        }

        vista.findViewById<TextView>(R.id.tvPublicacionNombre).text = p.nombre
        vista.findViewById<TextView>(R.id.tvPublicacionDia).text = p.diaYMoto()
        vista.findViewById<TextView>(R.id.tvPublicacionKm).text = "${Formato.miles(p.km)} km"
        vista.findViewById<TextView>(R.id.tvPublicacionInclinacion).apply {
            text = p.inclinaciones().orEmpty()
            contentDescription = p.inclinaciones()?.let { "Inclinación máxima $it" }
        }
        pintarBotones(vista, p)
    }

    /** Llevan la publicación de ahora: con la de antes, un segundo toque en el corazón no lo quitaría. */
    private fun pintarBotones(vista: View, p: PublicacionVista) {
        val contexto = vista.context
        vista.findViewById<View>(R.id.tarjetaPublicacion).setOnClickListener {
            contexto.startActivity(PublicacionActivity.intent(contexto, p.id))
        }
        vista.findViewById<View>(R.id.btnMasPublicacion).apply {
            visibility = if (p.autor.relacion == Relacion.YO) View.INVISIBLE else View.VISIBLE
            setOnClickListener { alPulsarMas(it, p) }
        }
        vista.findViewById<MaterialButton>(R.id.btnMeGusta).apply {
            pintarMeGusta(p)
            setOnClickListener { alPulsarMeGusta(p) }
        }
    }
}

/** Una lista de publicaciones con sus páginas, sus "me gusta" y sus denuncias: el feed y el perfil de alguien. */
class ListaPublicaciones(
    private val pantalla: Activity,
    private val lista: RecyclerView,
    cabecera: View?,
    private val pedir: (antesDe: Long?) -> retrofit2.Call<Pagina>,
    private val alAvisar: (Snackbar) -> Unit = {},
    private val alCambiar: (vacia: Boolean) -> Unit
) {
    private val adapter = PublicacionAdapter(cabecera, cabecera == null, ::cargarMas, ::abrirMenu, ::tocarMeGusta)
    private var publicaciones: List<PublicacionVista> = emptyList()
    private var siguiente: Long? = null
    private var pie = PublicacionAdapter.Pie.NINGUNO
    private var pidiendoMas = false
    /** Cuál es la última carga: lo que llegue de otra anterior ya no vale. */
    private var carga = 0

    val vacia get() = publicaciones.isEmpty()

    init {
        lista.adapter = adapter
    }

    /** Desde el principio. Si falla, se queda lo que hubiera. */
    fun cargar(alFallar: (String) -> Unit, alTerminar: () -> Unit) {
        val esta = ++carga
        pidiendoMas = false
        pedir(null).responder(pantalla, alFallar = { if (esta == carga) alFallar(it) }) { pagina ->
            if (esta != carga) return@responder
            val nuevas = pagina?.publicaciones.orEmpty()
            Comunidad.recibir(nuevas)
            siguiente = pagina?.siguiente
            pie = if (siguiente == null) PublicacionAdapter.Pie.NINGUNO else PublicacionAdapter.Pie.CARGANDO
            poner(nuevas)
            alTerminar()
        }
    }

    private fun cargarMas() {
        val desde = siguiente ?: return
        if (pidiendoMas) return
        pidiendoMas = true
        val esta = carga
        if (pie == PublicacionAdapter.Pie.ERROR) {
            pie = PublicacionAdapter.Pie.CARGANDO
            repasar()
        }
        pedir(desde).responder(pantalla, alFallar = {
            if (esta != carga) return@responder
            pidiendoMas = false
            pie = PublicacionAdapter.Pie.ERROR
            repasar()
        }) { pagina ->
            if (esta != carga) return@responder
            pidiendoMas = false
            val nuevas = pagina?.publicaciones.orEmpty()
            Comunidad.recibir(nuevas)
            siguiente = pagina?.siguiente
            if (siguiente == null) pie = PublicacionAdapter.Pie.NINGUNO
            poner(juntar(publicaciones, nuevas))
        }
    }

    /** Al volver de otra pantalla: los "me gusta" que se hayan dado allí, y fuera lo denunciado. */
    fun repasar() = poner(publicaciones)

    fun vaciar() {
        carga++
        siguiente = null
        pie = PublicacionAdapter.Pie.NINGUNO
        poner(emptyList())
    }

    private fun poner(nuevas: List<PublicacionVista>) {
        publicaciones = Comunidad.alDia(nuevas)
        // Con el pie a la vista, volver a pintarlo es lo que pide la página siguiente
        adapter.poner(publicaciones, pie)
        alCambiar(publicaciones.isEmpty() && siguiente == null)
    }

    private fun abrirMenu(boton: View, p: PublicacionVista) = menuPublicacion(pantalla, boton, p, ::avisar, ::repasar)

    private fun tocarMeGusta(p: PublicacionVista) = Comunidad.tocarMeGusta(p, alFallar = ::avisar) { if (!pantalla.isDestroyed) repasar() }

    private fun avisar(texto: String) {
        if (!pantalla.isDestroyed) Snackbar.make(lista, texto, Snackbar.LENGTH_LONG).also(alAvisar).show()
    }
}

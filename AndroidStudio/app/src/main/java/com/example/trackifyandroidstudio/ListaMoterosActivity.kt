package com.example.trackifyandroidstudio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText

/** Gente de la comunidad: buscar, solicitudes, seguidores, seguidos y a quién le gusta una ruta. Al tocar a alguien, su perfil. */
class ListaMoterosActivity : AppCompatActivity() {

    enum class Que(val titulo: String, val vacio: String, val vacioTexto: String) {
        BUSCAR("Buscar moteros", "Busca a tus amigos", "Escribe su nombre o su @usuario."),
        SOLICITUDES("Solicitudes", "No hay solicitudes", "Si tu cuenta es privada, aquí aceptas a quien quiera seguirte."),
        SEGUIDORES("Seguidores", "Aún no hay seguidores", "Aquí sale quien sigue esta cuenta."),
        SEGUIDOS("Seguidos", "Aún no sigue a nadie", "Aquí salen las cuentas a las que sigue."),
        ME_GUSTA("Le gusta a", "Aún no le gusta a nadie", "Solo tú puedes ver esta lista.")
    }

    companion object {
        private const val EXTRA_QUE = "extra_que"
        private const val EXTRA_USUARIO = "extra_usuario"
        private const val EXTRA_PUBLICACION = "extra_publicacion"
        private const val MIN_LETRAS = 2
        private const val ESPERA_AL_ESCRIBIR_MS = 300L

        fun intent(context: Context, que: Que, nombreUsuario: String? = null): Intent =
            Intent(context, ListaMoterosActivity::class.java).putExtra(EXTRA_QUE, que).putExtra(EXTRA_USUARIO, nombreUsuario)

        fun meGusta(context: Context, publicacionId: Long): Intent =
            intent(context, Que.ME_GUSTA).putExtra(EXTRA_PUBLICACION, publicacionId)
    }

    @Suppress("DEPRECATION")
    private val que by lazy { intent.getSerializableExtra(EXTRA_QUE) as? Que ?: Que.BUSCAR }
    private val usuario by lazy { intent.getStringExtra(EXTRA_USUARIO).orEmpty() }
    private val esMia by lazy { usuario == SessionManager(this).nombreUsuario() }

    private lateinit var rootView: View
    private lateinit var etBuscar: TextInputEditText
    private lateinit var recargar: SwipeRefreshLayout
    private lateinit var esqueleto: Esqueleto
    private lateinit var estado: View

    private val adapter = MoterosAdapter()
    private val alEscribir = Handler(Looper.getMainLooper())
    private var personas: List<Motero> = emptyList()
    private var cargada = false
    /** Cuál es la última petición: lo que llegue de una búsqueda anterior ya no vale. */
    private var peticion = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lista_moteros)
        prepararPantalla(findViewById(R.id.contenidoMoteros))
        rootView = findViewById(R.id.rootMoteros)
        etBuscar = findViewById(R.id.etBuscarMotero)
        recargar = findViewById(R.id.recargarMoteros)
        esqueleto = findViewById(R.id.esqueletoMoteros)
        estado = findViewById(R.id.estadoMoteros)

        findViewById<TextView>(R.id.tvTituloMoteros).text = que.titulo
        findViewById<RecyclerView>(R.id.rvMoteros).apply {
            layoutManager = LinearLayoutManager(this@ListaMoterosActivity)
            adapter = this@ListaMoterosActivity.adapter
        }
        recargar.ponerColores()
        recargar.setOnRefreshListener { cargar() }
        recargar.isEnabled = que != Que.BUSCAR

        if (que == Que.BUSCAR) {
            findViewById<View>(R.id.tilBuscarMotero).isVisible = true
            etBuscar.doAfterTextChanged {
                alEscribir.removeCallbacksAndMessages(null)
                alEscribir.postDelayed(::cargar, ESPERA_AL_ESCRIBIR_MS)
            }
            etBuscar.setOnEditorActionListener { _, _, _ -> cerrarTeclado(); true }
            if (savedInstanceState == null) {
                etBuscar.requestFocus()
                etBuscar.post { ViewCompat.getWindowInsetsController(etBuscar)?.show(WindowInsetsCompat.Type.ime()) }
            }
        }
    }

    /** Se pide también al volver de un perfil: allí se ha podido bloquear o dejar de seguir a alguien. */
    override fun onStart() {
        super.onStart()
        cargar()
    }

    override fun onDestroy() {
        super.onDestroy()
        alEscribir.removeCallbacksAndMessages(null)
    }

    private fun cerrarTeclado() = ViewCompat.getWindowInsetsController(etBuscar)?.hide(WindowInsetsCompat.Type.ime())

    private fun texto() = etBuscar.text?.toString()?.trim()?.removePrefix("@").orEmpty()

    private fun cargar() {
        val esta = ++peticion
        val api = RetrofitClient.comunidad
        val llamada = when (que) {
            Que.BUSCAR -> {
                if (texto().length < MIN_LETRAS) {
                    cargada = false
                    return pintar(emptyList())
                }
                api.buscar(texto())
            }
            Que.SOLICITUDES -> api.solicitudes()
            Que.SEGUIDORES -> api.seguidores(usuario)
            Que.SEGUIDOS -> api.seguidos(usuario)
            Que.ME_GUSTA -> api.quienesDieronMeGusta(intent.getLongExtra(EXTRA_PUBLICACION, -1L))
        }
        if (!cargada) {
            estado.isVisible = false
            esqueleto.mostrar()
        }
        llamada.responder(this, alFallar = { if (esta == peticion) fallo(it) }) {
            if (esta != peticion) return@responder
            cargada = true
            pintar(it.orEmpty())
        }
    }

    private fun fallo(motivo: String) {
        recargar.isRefreshing = false
        esqueleto.ocultar()
        if (cargada) avisar(motivo)
        else {
            personas = emptyList()
            adapter.notifyDataSetChanged()
            estado.pintarEstado(R.drawable.ic_cloud_off, "No se pudo cargar", motivo, "Reintentar", ::cargar)
        }
    }

    private fun pintar(nuevas: List<Motero>) {
        recargar.isRefreshing = false
        esqueleto.ocultar()
        personas = nuevas
        adapter.notifyDataSetChanged()
        if (que == Que.SOLICITUDES) Comunidad.solicitudes.value = nuevas.size
        if (nuevas.isNotEmpty()) estado.isVisible = false
        else if (que == Que.BUSCAR && cargada) estado.pintarEstado(
            R.drawable.ic_search, "No hay nadie con ese nombre", "Prueba con su @usuario. Puede que aún no esté en la comunidad."
        )
        else estado.pintarEstado(if (que == Que.BUSCAR) R.drawable.ic_search else R.drawable.ic_comunidad, que.vacio, que.vacioTexto)
    }

    private fun avisar(texto: String) = Snackbar.make(rootView, texto, Snackbar.LENGTH_LONG).show()

    // ---------- Lo que se hace desde la lista ----------

    private fun contestar(persona: Motero, aceptar: Boolean) {
        val api = RetrofitClient.comunidad
        quitarFila(persona, if (aceptar) api.aceptar(persona.nombreUsuario) else api.rechazar(persona.nombreUsuario))
    }

    private fun confirmarQuitar(persona: Motero) {
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Quitar a @${persona.nombreUsuario}?")
            .setMessage("Dejará de seguirte. No le llegará ningún aviso.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Quitar seguidor") { _, _ ->
                quitarFila(persona, RetrofitClient.comunidad.quitarSeguidor(persona.nombreUsuario))
            }
            .show()
            .marcarDestructivo()
    }

    /** Desaparece al tocar; si falla, se vuelve a pedir la lista, que es la que sabe cómo ha quedado. */
    private fun quitarFila(persona: Motero, llamada: retrofit2.Call<Void>) {
        peticion++
        pintar(personas.filter { it.nombreUsuario != persona.nombreUsuario })
        llamada.responder(this, alFallar = {
            avisar(it)
            cargar()
        }) {}
    }

    private inner class MoterosAdapter : RecyclerView.Adapter<MoteroHolder>() {
        override fun getItemCount() = personas.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            MoteroHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_motero, parent, false))

        override fun onBindViewHolder(holder: MoteroHolder, position: Int) = holder.pintar(personas[position])
    }

    private inner class MoteroHolder(vista: View) : RecyclerView.ViewHolder(vista) {
        fun pintar(persona: Motero) {
            val arroba = "@${persona.nombreUsuario}"
            itemView.findViewById<View>(R.id.avatarItem).pintarAvatar(persona.nombre, persona.nombreUsuario, persona.fotoURL)
            itemView.findViewById<TextView>(R.id.tvItemMoteroNombre).text = persona.nombre?.takeIf { it.isNotBlank() } ?: persona.nombreUsuario
            itemView.findViewById<TextView>(R.id.tvItemMoteroUsuario).text = when (persona.relacion) {
                Relacion.YO -> "$arroba · Tú"
                Relacion.SIGUIENDO -> "$arroba · Siguiendo"
                Relacion.SOLICITADO -> "$arroba · Solicitado"
                Relacion.NINGUNA -> arroba
            }
            itemView.setOnClickListener { startActivity(PerfilMoteroActivity.intent(this@ListaMoterosActivity, persona.nombreUsuario)) }

            itemView.findViewById<MaterialButton>(R.id.btnItemMotero).apply {
                val solicitud = que == Que.SOLICITUDES
                isVisible = solicitud || (que == Que.SEGUIDORES && esMia)
                text = if (solicitud) "Aceptar" else "Quitar"
                contentDescription = "$text a $arroba"
                setOnClickListener { if (solicitud) contestar(persona, aceptar = true) else confirmarQuitar(persona) }
            }
            itemView.findViewById<View>(R.id.btnItemRechazar).apply {
                isVisible = que == Que.SOLICITUDES
                contentDescription = "Rechazar a $arroba"
                setOnClickListener { contestar(persona, aceptar = false) }
            }
        }
    }
}

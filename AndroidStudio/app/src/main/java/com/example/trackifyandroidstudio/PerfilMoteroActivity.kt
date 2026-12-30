package com.example.trackifyandroidstudio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

/** Rellena fila_comunidad.xml. Seguidores y seguidos se abren si se pueden ver. */
fun View.pintarComunidad(perfil: Perfil, alTocarRutas: (() -> Unit)? = null) {
    fun cifra(id: Int, nombre: String, valor: Long, alTocar: (() -> Unit)?) = findViewById<View>(id).run {
        pintarCifra(nombre, Formato.miles(valor))
        findViewById<TextView>(R.id.tvCifraValor).encogerSiNoCabe()
        contentDescription = "$nombre, $valor"
        if (alTocar == null) setOnClickListener(null) else setOnClickListener { alTocar() }
        isClickable = alTocar != null
    }
    fun lista(que: ListaMoterosActivity.Que): (() -> Unit)? =
        if (perfil.puedeVer) ({ context.startActivity(ListaMoterosActivity.intent(context, que, perfil.nombreUsuario)) }) else null
    cifra(R.id.cifraPublicadas, "Rutas", perfil.rutas, alTocarRutas)
    cifra(R.id.cifraKm, "Km", perfil.km, null)
    cifra(R.id.cifraSeguidores, "Seguidores", perfil.seguidores, lista(ListaMoterosActivity.Que.SEGUIDORES))
    cifra(R.id.cifraSeguidos, "Seguidos", perfil.seguidos, lista(ListaMoterosActivity.Que.SEGUIDOS))
}

/** El perfil de alguien de la comunidad (también el de uno mismo): quién es, seguirle y lo que ha publicado. */
class PerfilMoteroActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_USUARIO = "extra_usuario"

        fun intent(context: Context, nombreUsuario: String): Intent =
            Intent(context, PerfilMoteroActivity::class.java).putExtra(EXTRA_USUARIO, nombreUsuario)
    }

    private val usuario by lazy { intent.getStringExtra(EXTRA_USUARIO).orEmpty() }
    private lateinit var rootView: View
    private lateinit var cabecera: View
    private lateinit var recargar: SwipeRefreshLayout
    private lateinit var esqueleto: Esqueleto
    private lateinit var estado: View
    private lateinit var btnMas: View
    private lateinit var lista: ListaPublicaciones

    private var perfil: Perfil? = null
    private var enviando = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_perfil_motero)
        prepararPantalla(findViewById(R.id.contenidoMotero))
        rootView = findViewById(R.id.rootMotero)
        recargar = findViewById(R.id.recargarMotero)
        esqueleto = findViewById(R.id.esqueletoMotero)
        estado = findViewById(R.id.estadoMotero)
        btnMas = findViewById(R.id.btnMas)
        btnMas.setOnClickListener { abrirMenu() }

        val rv = findViewById<RecyclerView>(R.id.rvMotero)
        rv.layoutManager = LinearLayoutManager(this)
        cabecera = layoutInflater.inflate(R.layout.cabecera_motero, rv, false)
        cabecera.findViewById<View>(R.id.btnSeguir).setOnClickListener { seguir() }
        cabecera.findViewById<View>(R.id.btnSiguiendo).setOnClickListener { confirmarDejar() }
        lista = ListaPublicaciones(
            this, rv, cabecera, pedir = { RetrofitClient.comunidad.publicacionesDe(usuario, it) }
        ) { vacia -> pintarSinRutas(vacia) }
        recargar.ponerColores()
        recargar.setOnRefreshListener { cargar() }
        recargar.isVisible = false
        cargar()
    }

    override fun onResume() {
        super.onResume()
        if (perfil != null) lista.repasar()
    }

    private fun cargar() {
        if (perfil == null) {
            estado.isVisible = false
            esqueleto.mostrar()
        }
        RetrofitClient.comunidad.perfil(usuario).responder(this, ::fallo) { nuevo ->
            if (nuevo == null) return@responder fallo("Vuelve a probar.")
            if (!nuevo.puedeVer) {
                lista.vaciar()
                mostrar(nuevo)
            } else lista.cargar(::fallo) { mostrar(nuevo) }
        }
    }

    private fun mostrar(nuevo: Perfil) {
        pintar(nuevo)
        esqueleto.ocultar()
        estado.isVisible = false
        recargar.isVisible = true
        recargar.isRefreshing = false
        pintarSinRutas(lista.vacia)
    }

    private fun fallo(motivo: String) {
        recargar.isRefreshing = false
        esqueleto.ocultar()
        when {
            perfil != null && motivo != NO_DISPONIBLE -> avisar(motivo)
            motivo == NO_DISPONIBLE -> {
                recargar.isVisible = false
                btnMas.visibility = View.INVISIBLE
                estado.pintarEstado(R.drawable.ic_profile, "Este perfil no está disponible", "Puede que ya no exista.", "Volver", ::finish)
            }
            else -> estado.pintarEstado(R.drawable.ic_cloud_off, "No se pudo cargar el perfil", motivo, "Reintentar", ::cargar)
        }
    }

    private fun pintar(p: Perfil) {
        perfil = p
        val nombre = p.nombre?.takeIf { it.isNotBlank() } ?: p.nombreUsuario
        cabecera.findViewById<View>(R.id.avatarMotero).apply {
            pintarAvatar(p.nombre, p.nombreUsuario, p.fotoURL)
            findViewById<TextView>(R.id.tvAvatarInicial).textSize = 32f
        }
        cabecera.findViewById<TextView>(R.id.tvMoteroNombre).text = nombre
        cabecera.findViewById<TextView>(R.id.tvMoteroUsuario).text =
            listOfNotNull("@${p.nombreUsuario}", p.pais?.takeIf { it.isNotBlank() }).joinToString(" · ")
        cabecera.findViewById<TextView>(R.id.tvMoteroBio).apply {
            text = p.biografia
            isVisible = !p.biografia.isNullOrBlank()
        }
        cabecera.findViewById<View>(R.id.filaComunidad).pintarComunidad(p)

        btnMas.visibility = if (p.relacion == Relacion.YO) View.INVISIBLE else View.VISIBLE
        cabecera.findViewById<View>(R.id.btnSeguir).isVisible = p.relacion == Relacion.NINGUNA
        cabecera.findViewById<MaterialButton>(R.id.btnSiguiendo).apply {
            isVisible = p.relacion == Relacion.SIGUIENDO || p.relacion == Relacion.SOLICITADO
            text = if (p.relacion == Relacion.SOLICITADO) "Solicitado" else "Siguiendo"
        }
    }

    private fun pintarSinRutas(vacia: Boolean) {
        val p = perfil ?: return
        cabecera.findViewById<TextView>(R.id.tvMoteroSinRutas).apply {
            isVisible = vacia || !p.puedeVer
            text = when {
                !p.puedeVer && p.relacion == Relacion.SOLICITADO -> "Verás sus rutas cuando acepte tu solicitud."
                !p.puedeVer -> "Esta cuenta es privada. Síguela para ver sus rutas."
                p.relacion == Relacion.YO -> "Aún no has publicado ninguna ruta. Abre una de las tuyas y, en ⋯, elige Publicar ruta."
                else -> "Aún no ha publicado ninguna ruta."
            }
        }
    }

    // ---------- Seguir ----------

    private fun seguir() = perfil?.let { cambiar(it.alSeguir(), RetrofitClient.comunidad.seguir(usuario)) }

    private fun confirmarDejar() {
        val p = perfil ?: return
        val pedida = p.relacion == Relacion.SOLICITADO
        MaterialAlertDialogBuilder(this)
            .setTitle(if (pedida) "¿Cancelar la solicitud?" else "¿Dejar de seguir a @$usuario?")
            .setMessage(
                when {
                    pedida -> "No le llegará ningún aviso."
                    p.publica -> "Sus rutas dejarán de salir en Comunidad. No le llegará ningún aviso."
                    else -> "Su cuenta es privada: para volver a ver sus rutas tendrá que aceptarte otra vez."
                }
            )
            .setNegativeButton("Volver", null)
            .setPositiveButton(if (pedida) "Cancelar solicitud" else "Dejar de seguir") { _, _ ->
                cambiar(p.alDejarDeSeguir(), RetrofitClient.comunidad.dejarDeSeguir(usuario))
            }
            .show()
            .marcarDestructivo()
    }

    /** Se ve al tocar y, si falla, vuelve atrás. Vale lo que diga el servidor: puede que ya nos siguiera o haya cambiado de tipo. */
    private fun cambiar(previsto: Perfil, llamada: retrofit2.Call<Perfil>) {
        val antes = perfil ?: return
        if (enviando) return
        enviando = true
        pintar(previsto)
        Comunidad.feedViejo = true
        llamada.responder(this, alFallar = { motivo ->
            enviando = false
            pintar(antes)
            avisar(motivo)
        }) { nuevo ->
            enviando = false
            if (nuevo == null) return@responder
            if (nuevo.puedeVer == antes.puedeVer) {
                pintar(nuevo)
                pintarSinRutas(lista.vacia)
            } else cargar()
        }
    }

    // ---------- Bloquear y denunciar ----------

    private fun abrirMenu() {
        PopupMenu(this, btnMas, Gravity.END).apply {
            menu.add(0, 1, 0, "Bloquear")
            menu.add(0, 2, 1, "Denunciar")
            setOnMenuItemClickListener {
                if (it.itemId == 1) confirmarBloquear() else denunciar()
                true
            }
            show()
        }
    }

    private fun confirmarBloquear() {
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Bloquear a @$usuario?")
            .setMessage(
                "Dejaréis de seguiros y ninguno podrá encontrar al otro. No le llegará ningún aviso.\n\n" +
                    "Puedes desbloquear en Ajustes › Comunidad."
            )
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Bloquear") { _, _ ->
                RetrofitClient.comunidad.bloquear(usuario).responder(this, ::avisar) {
                    Comunidad.feedViejo = true
                    finish()
                }
            }
            .show()
            .marcarDestructivo()
    }

    private fun denunciar() = HojaDenuncia(this, "Denunciar a @$usuario", { motivo, comentario ->
        NuevaDenuncia(motivo, comentario, nombreUsuario = usuario)
    }) { avisar("Denuncia enviada. Si no quieres verle más, puedes bloquearle.") }.abrir()

    private fun avisar(texto: String) = Snackbar.make(rootView, texto, Snackbar.LENGTH_LONG).show()
}

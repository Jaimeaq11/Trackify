package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.color.MaterialColors
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.R as M

/**
 * Las rutas que publican los moteros a los que sigues, y las tuyas. A quien no ha entrado en la comunidad se le invita
 * y se le enseñan sus últimas rutas.
 */
class InicioFragment : Fragment(R.layout.fragment_inicio) {

    private lateinit var recargar: SwipeRefreshLayout
    private lateinit var esqueleto: Esqueleto
    private lateinit var rvFeed: RecyclerView
    private lateinit var estado: View
    private lateinit var vacio: View
    private lateinit var fuera: View
    private lateinit var lista: ListaPublicaciones
    private lateinit var sesion: SessionManager

    private var cargada = false
    private var porAnimar = true
    /** Si lo que se ve es el feed (true) o la invitación a entrar. */
    private var dentro = false
    /** Las tuyas que ya se ven estando fuera, para no repintarlas si no han cambiado. */
    private var ultimas: List<RutaResponse> = emptyList()

    private val abrirRuta = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK) {
            resultado.data?.getStringExtra(RutaDetalleActivity.EXTRA_MENSAJE)?.let { avisar(it, Snackbar.LENGTH_SHORT) }
        }
    }

    private val entrar = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (view != null) cargar()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        sesion = SessionManager(requireContext())
        recargar = view.findViewById(R.id.recargarFeed)
        esqueleto = view.findViewById(R.id.esqueletoFeed)
        rvFeed = view.findViewById(R.id.rvFeed)
        estado = view.findViewById(R.id.estadoFeed)
        vacio = view.findViewById(R.id.vacioFeed)
        fuera = view.findViewById(R.id.fueraFeed)

        rvFeed.layoutManager = LinearLayoutManager(requireContext())
        lista = ListaPublicaciones(
            requireActivity(), rvFeed, cabecera = null, pedir = { RetrofitClient.comunidad.feed(it) },
            alAvisar = { it.encimaDeLaBarra(activity) }
        ) { vacia -> if (dentro && cargada) ensenar(if (vacia) vacio else null) }
        recargar.ponerColores()
        recargar.setOnRefreshListener { cargar() }
        recargar.setOnChildScrollUpCallback { _, _ ->
            (listOf(vacio, fuera).firstOrNull { it.isVisible } ?: rvFeed).canScrollVertically(-1)
        }

        view.findViewById<View>(R.id.btnVacioBuscar).setOnClickListener { buscar() }
        view.findViewById<View>(R.id.btnVacioInvitar).setOnClickListener { invitar() }
        view.findViewById<View>(R.id.btnVerTodas).setOnClickListener { (activity as? MainActivity)?.irARutas() }
        view.findViewById<RecyclerView>(R.id.rvUltimasRutas).layoutManager = LinearLayoutManager(requireContext())

        view.findViewById<View>(R.id.btnBuscarMoteros).setOnClickListener { buscar() }
        view.findViewById<View>(R.id.btnSolicitudes).setOnClickListener {
            startActivity(ListaMoterosActivity.intent(requireContext(), ListaMoterosActivity.Que.SOLICITUDES))
        }
        Comunidad.solicitudes.observe(viewLifecycleOwner) { cuantas ->
            view.findViewById<View>(R.id.puntoSolicitudes).isVisible = cuantas > 0
            view.findViewById<View>(R.id.btnSolicitudes).contentDescription = when (cuantas) {
                0 -> "Solicitudes"
                1 -> "Solicitudes, 1 pendiente"
                else -> "Solicitudes, $cuantas pendientes"
            }
        }
        pintarBotones(sesion.enComunidad())
    }

    override fun onResume() {
        super.onResume()
        if (!isHidden) alVerse()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (hidden) porAnimar = true
        else if (view != null) {
            alVerse()
            if (cargada && !lista.vacia) animar()
        }
    }

    /** La primera vez, si algo ha cambiado o si se ha entrado o salido, se pide otra vez. Si no, basta con repasar lo que hay. */
    private fun alVerse() = when {
        !cargada || Comunidad.feedViejo || dentro != sesion.enComunidad() -> cargar()
        dentro -> lista.repasar()
        fuera.isVisible -> pedirUltimas()
        else -> Unit
    }

    /** Encima de la lista solo va una cosa: un aviso, el vacío o la invitación. Con null, ninguna. */
    private fun ensenar(cual: View?) = listOf(estado, vacio, fuera).forEach { Animaciones.mostrar(it, it === cual) }

    private fun avisar(texto: String, duracion: Int = Snackbar.LENGTH_LONG) =
        Snackbar.make(rvFeed, texto, duracion).encimaDeLaBarra(activity).show()

    private fun pintarBotones(visibles: Boolean) {
        view?.findViewById<View>(R.id.btnBuscarMoteros)?.isVisible = visibles
        view?.findViewById<View>(R.id.zonaSolicitudes)?.isVisible = visibles
    }

    private fun cargar() {
        val pantalla = activity ?: return
        if (lista.vacia && !fuera.isVisible) mostrarSilueta() else recargar.isRefreshing = true
        Comunidad.feedViejo = false

        // Quien ya estaba dentro no espera a esta respuesta para ver el feed
        val estaba = sesion.enComunidad()
        if (estaba) cargarFeed()
        RetrofitClient.comunidad.estado().responder(pantalla, alFallar = { if (!estaba) mostrarError(it) }) { nuevo ->
            if (nuevo == null) return@responder
            Comunidad.guardar(pantalla, nuevo)
            if (!nuevo.activo) mostrarFuera(nuevo) else if (!estaba) cargarFeed()
        }
    }

    private fun cargarFeed() {
        dentro = true
        pintarBotones(true)
        if (fuera.isVisible) mostrarSilueta() // acaba de entrar: la invitación ya sobra
        lista.cargar(alFallar = { if (dentro) mostrarError(it) }) {
            terminar()
            ensenar(if (lista.vacia) vacio else null)
            if (!lista.vacia && porAnimar && !isHidden) animar()
        }
    }

    private fun mostrarSilueta() {
        ensenar(null)
        esqueleto.mostrar()
    }

    private fun terminar() {
        cargada = true
        recargar.isRefreshing = false
        esqueleto.ocultar()
    }

    private fun animar() {
        porAnimar = false
        rvFeed.post { if (view != null) Animaciones.cascada(rvFeed) }
    }

    private fun mostrarError(motivo: String) {
        terminar()
        Comunidad.feedViejo = true // al volver a la pestaña se intenta otra vez
        if (lista.vacia && !fuera.isVisible) {
            cargada = false
            ensenar(estado)
            estado.pintarEstado(R.drawable.ic_cloud_off, "No se pudo cargar", motivo, "Reintentar", ::cargar)
        } else avisar(motivo)
    }

    private fun mostrarFuera(quien: Estado) {
        dentro = false
        lista.vaciar()
        terminar()
        pintarBotones(false)
        val conAviso = quien.suspendido || quien.dentro
        ensenar(if (conAviso) estado else fuera)
        when {
            quien.suspendido -> estado.pintarEstado(
                R.drawable.ic_comunidad, "Tu cuenta está suspendida",
                "No puedes usar la comunidad. Tus rutas siguen siendo tuyas y puedes grabar como siempre.", "Leer las normas"
            ) { (activity as? AppCompatActivity)?.abrirWeb("normas") }
            quien.dentro -> estado.pintarEstado(
                R.drawable.ic_comunidad, "Las normas han cambiado",
                "Léelas y acéptalas para seguir en la comunidad.", "Ver las normas"
            ) { abrirEntrada(quien) }
            else -> {
                fuera.findViewById<View>(R.id.btnEntrarComunidad).setOnClickListener { abrirEntrada(quien) }
                pedirUltimas()
            }
        }
    }

    /** Fuera de la comunidad, tus tres últimas. Si no llegan, se queda lo que hubiera. */
    private fun pedirUltimas() {
        val pantalla = activity ?: return
        RetrofitClient.api.obtenerMisRutas("Bearer ${sesion.obtenerToken().orEmpty()}").responder(pantalla, alFallar = {}) { rutas ->
            if (rutas != null && view != null) pintarUltimas(rutas)
        }
    }

    private fun pintarUltimas(rutas: List<RutaResponse>) {
        fuera.findViewById<View>(R.id.ultimasRutas).isVisible = rutas.isNotEmpty()
        val nuevas = rutas.take(3) // ya vienen con la más reciente primero
        if (nuevas == ultimas) return
        ultimas = nuevas
        fuera.findViewById<RecyclerView>(R.id.rvUltimasRutas).adapter =
            RutaAdapter(nuevas, conMoto = FiltroRutas.motos(rutas).size > 1, conCandado = false) { ruta ->
                abrirRuta.launch(
                    Intent(requireContext(), RutaDetalleActivity::class.java).putExtra(RutaDetalleActivity.EXTRA_RUTA, ruta)
                )
            }
    }

    private fun abrirEntrada(quien: Estado) = entrar.launch(EntrarComunidadActivity.intent(requireContext(), quien))

    private fun buscar() = startActivity(ListaMoterosActivity.intent(requireContext(), ListaMoterosActivity.Que.BUSCAR))

    private fun invitar() {
        val yo = sesion.nombreUsuario()?.let { " Mi usuario es @$it." }.orEmpty()
        val texto = "Grabo mis rutas en moto con Trackify.$yo Descárgala aquí: ${RetrofitClient.BASE_URL}descargar"
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto), null))
    }
}

/** Los colores de la app en la rueda de "desliza para recargar". */
fun SwipeRefreshLayout.ponerColores() {
    setColorSchemeColors(MaterialColors.getColor(this, M.attr.colorOnSurface))
    setProgressBackgroundColorSchemeColor(MaterialColors.getColor(this, M.attr.colorSurfaceContainer))
}

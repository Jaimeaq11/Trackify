package com.example.trackifyandroidstudio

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
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.R as M

/** Las rutas que publican los moteros a los que sigues, y las tuyas. A quien no ha entrado se le cuenta qué es. */
class ComunidadFragment : Fragment(R.layout.fragment_comunidad) {

    private lateinit var recargar: SwipeRefreshLayout
    private lateinit var esqueleto: Esqueleto
    private lateinit var rvFeed: RecyclerView
    private lateinit var estado: View
    private lateinit var lista: ListaPublicaciones
    private lateinit var sesion: SessionManager

    private var cargada = false
    private var porAnimar = true
    /** Si lo que se ve es el feed (true) o la invitación a entrar. */
    private var dentro = false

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

        rvFeed.layoutManager = LinearLayoutManager(requireContext())
        lista = ListaPublicaciones(
            requireActivity(), rvFeed, cabecera = null, pedir = { RetrofitClient.comunidad.feed(it) },
            alAvisar = { it.encimaDeLaBarra(activity) }
        ) { vacia -> if (dentro && cargada) if (vacia) mostrarVacio() else estado.isVisible = false }
        recargar.ponerColores()
        recargar.setOnRefreshListener { cargar() }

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
    private fun alVerse() {
        if (!cargada || Comunidad.feedViejo || dentro != sesion.enComunidad()) cargar() else if (dentro) lista.repasar()
    }

    private fun pintarBotones(visibles: Boolean) {
        view?.findViewById<View>(R.id.btnBuscarMoteros)?.isVisible = visibles
        view?.findViewById<View>(R.id.zonaSolicitudes)?.isVisible = visibles
    }

    private fun cargar() {
        val pantalla = activity ?: return
        if (lista.vacia) {
            estado.isVisible = false
            esqueleto.mostrar()
        } else recargar.isRefreshing = true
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
        lista.cargar(alFallar = { if (dentro) mostrarError(it) }) {
            terminar()
            if (lista.vacia) mostrarVacio() else {
                estado.isVisible = false
                if (porAnimar && !isHidden) animar()
            }
        }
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
        if (lista.vacia) {
            cargada = false
            segundoBoton(null) {}
            estado.pintarEstado(R.drawable.ic_cloud_off, "No se pudo cargar la comunidad", motivo, "Reintentar", ::cargar)
        } else com.google.android.material.snackbar.Snackbar
            .make(rvFeed, motivo, com.google.android.material.snackbar.Snackbar.LENGTH_LONG).encimaDeLaBarra(activity).show()
    }

    private fun mostrarVacio() {
        estado.pintarEstado(
            R.drawable.ic_comunidad, "Aquí verás las rutas de otros",
            "Sigue a otros moteros para ver aquí sus rutas.", "Buscar moteros", ::buscar
        )
        segundoBoton("Invitar a un amigo", ::invitar)
    }

    private fun mostrarFuera(quien: Estado) {
        dentro = false
        lista.vaciar()
        terminar()
        pintarBotones(false)
        segundoBoton(null) {}
        when {
            quien.suspendido -> estado.pintarEstado(
                R.drawable.ic_comunidad, "Tu cuenta está suspendida",
                "No puedes usar la comunidad. Tus rutas siguen siendo tuyas y puedes grabar como siempre.", "Leer las normas"
            ) { (activity as? AppCompatActivity)?.abrirWeb("normas") }
            quien.dentro -> estado.pintarEstado(
                R.drawable.ic_comunidad, "Las normas han cambiado",
                "Léelas y acéptalas para seguir en la comunidad.", "Ver las normas"
            ) { abrirEntrada(quien) }
            else -> estado.pintarEstado(
                R.drawable.ic_comunidad, "Comparte tus rutas",
                "Sigue a otros moteros y enséñales las rutas que tú elijas. Nadie verá tu velocidad, y puedes ocultar la zona de tu casa.",
                "Entrar en la comunidad"
            ) { abrirEntrada(quien) }
        }
    }

    private fun abrirEntrada(quien: Estado) = entrar.launch(EntrarComunidadActivity.intent(requireContext(), quien))

    private fun segundoBoton(texto: String?, accion: () -> Unit) = estado.findViewById<MaterialButton>(R.id.btnEstadoVacio2).run {
        isVisible = texto != null
        text = texto
        setOnClickListener { accion() }
    }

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

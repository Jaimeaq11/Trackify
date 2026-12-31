package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.snackbar.Snackbar
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/** Quién eres, tus motos y lo que has publicado. A quien no está en la comunidad no le salen ni las cifras ni las publicadas. */
class PerfilFragment : Fragment(R.layout.fragment_perfil) {

    private lateinit var sessionManager: SessionManager
    private lateinit var rootView: View
    private lateinit var tvTitulo: TituloQueCabe
    private lateinit var candado: View
    private lateinit var rvPerfil: RecyclerView
    /** La primera fila de la lista: todo menos el título y las tarjetas de ruta. */
    private lateinit var cabecera: View
    private lateinit var lista: ListaPublicaciones

    private var perfil: Perfil? = null
    private var pidiendoComunidad: Call<Perfil>? = null
    /** De qué @usuario son las publicadas que se ven o se están pidiendo. */
    private var publicadasDe: String? = null

    private lateinit var contenedorMotos: LinearLayout
    private lateinit var tvMotosVacio: TextView
    private lateinit var btnReintentar: View

    // Al volver de una moto o de añadirla se recarga la lista
    private val motoLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (view == null) return@registerForActivityResult
        resultado.data?.getStringExtra(MotoDetalleActivity.EXTRA_MENSAJE)?.let {
            Snackbar.make(rootView, it, Snackbar.LENGTH_SHORT).encimaDeLaBarra(activity).show()
        }
        cargarMotos()
    }

    private val editarPerfilLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (!isAdded) return@registerForActivityResult
        refrescarDatosEnPantalla()
        if (resultado.resultCode == Activity.RESULT_OK) {
            Snackbar.make(rootView, "Perfil actualizado", Snackbar.LENGTH_SHORT).encimaDeLaBarra(activity).show()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sessionManager = SessionManager(requireContext())

        rootView = view.findViewById(R.id.rootPerfil)
        tvTitulo = view.findViewById(R.id.tvTituloPerfil)
        candado = view.findViewById(R.id.ivCuentaPrivada)
        rvPerfil = view.findViewById(R.id.rvPerfil)
        rvPerfil.layoutManager = LinearLayoutManager(requireContext())
        cabecera = layoutInflater.inflate(R.layout.cabecera_propio, rvPerfil, false)
        lista = ListaPublicaciones(
            requireActivity(), rvPerfil, cabecera,
            pedir = { RetrofitClient.comunidad.publicacionesDe(publicadasDe.orEmpty(), it) },
            alAvisar = { it.encimaDeLaBarra(activity) }
        ) {}

        refrescarDatosEnPantalla()
        pintarTitulo()

        view.findViewById<View>(R.id.btnEditarPerfil).setOnClickListener { abrirEditarPerfil() }
        cabecera.findViewById<View>(R.id.avatarPerfil).setOnClickListener { abrirEditarPerfil() }
        view.findViewById<View>(R.id.btnAjustes).setOnClickListener {
            startActivity(Intent(requireContext(), AjustesActivity::class.java))
        }

        contenedorMotos = cabecera.findViewById(R.id.contenedorMotos)
        tvMotosVacio = cabecera.findViewById(R.id.tvMotosVacio)
        btnReintentar = cabecera.findViewById(R.id.btnReintentarMotos)
        btnReintentar.setOnClickListener { cargarMotos() }
        cabecera.findViewById<View>(R.id.btnAnadirMoto).setOnClickListener {
            motoLauncher.launch(Intent(requireContext(), MotoFormActivity::class.java))
        }
        cabecera.findViewById<View>(R.id.btnReintentarPublicadas).setOnClickListener {
            pintarPublicadas(null)
            cargarComunidad(alEntrar = true) // también las cifras, que habrán fallado igual
        }
        // Recién iniciada la sesión, puede que se abra Perfil antes de saber si se está en la comunidad
        Comunidad.solicitudes.observe(viewLifecycleOwner) {
            if (isResumed && !isHidden && sessionManager.nombreUsuario() != publicadasDe) cargarComunidad(alEntrar = false)
        }
        cargarMotos() // aunque aún no se vea: al entrar la primera vez ya están
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && view != null) {
            rvPerfil.post { if (view != null) Animaciones.cascada(rvPerfil) }
            refrescarDatosEnPantalla()
            cargarComunidad(alEntrar = true)
            cargarPerfil()
            cargarMotos()
        }
    }

    /** También al volver de una lista de seguidores o de Ajustes, donde se puede entrar o salir. */
    override fun onResume() {
        super.onResume()
        if (isHidden) return
        cargarComunidad(alEntrar = false)
        cargarPerfil()
    }

    // ---------- Comunidad ----------

    /**
     * Las cifras se piden siempre; si no llegan, se quedan las que hubiera. Las publicadas, solo [alEntrar] en la pestaña:
     * al volver de otra pantalla se perdería por dónde ibas.
     */
    private fun cargarComunidad(alEntrar: Boolean) {
        if (view == null) return
        val usuario = sessionManager.nombreUsuario()
        pidiendoComunidad?.cancel()
        val haCambiado = usuario != publicadasDe // ha entrado, ha salido o se ha cambiado el @usuario
        if (haCambiado) {
            publicadasDe = usuario
            perfil = null
            lista.vaciar()
            cabecera.findViewById<View>(R.id.filaComunidad).isVisible = false
            cabecera.findViewById<View>(R.id.seccionPublicadas).isVisible = usuario != null
            pintarPublicadas(null)
        }
        pintarTitulo()
        if (usuario == null) return

        if (alEntrar || haCambiado) cargarPublicadas() else {
            val habia = !lista.vacia
            lista.repasar()
            if (habia && lista.vacia) pintarPublicadas(SIN_PUBLICADAS) // la última ya no existe
        }
        pidiendoComunidad = RetrofitClient.comunidad.perfil(usuario).also { llamada ->
            llamada.responder(requireActivity(), alFallar = {}) { nuevo ->
                if (nuevo == null || view == null || llamada.isCanceled) return@responder
                perfil = nuevo
                cabecera.pintarCabecera(nuevo, ::bajarAPublicadas)
                pintarTitulo()
            }
        }
    }

    private fun pintarTitulo() {
        candado.isVisible = perfil?.publica == false
        val usuario = sessionManager.nombreUsuario()
        if (usuario != null) tvTitulo.poner("@$usuario", 24) else tvTitulo.poner("Perfil", 32)
    }

    private fun bajarAPublicadas() =
        rvPerfil.smoothScrollBy(0, cabecera.top + cabecera.findViewById<View>(R.id.seccionPublicadas).top)

    private fun cargarPublicadas() = lista.cargar(alFallar = { motivo ->
        pintarPublicadas("No se pudieron cargar tus rutas publicadas. $motivo", conReintentar = true)
    }) { pintarPublicadas(SIN_PUBLICADAS) }

    /** Lo que va debajo de "Publicadas" mientras no hay tarjetas: el [aviso] o, sin él, la silueta de que están cargando. */
    private fun pintarPublicadas(aviso: String?, conReintentar: Boolean = false) {
        val sinTarjetas = lista.vacia
        cabecera.findViewById<Esqueleto>(R.id.esqueletoPublicadas).run { if (sinTarjetas && aviso == null) mostrar() else ocultar() }
        cabecera.findViewById<TextView>(R.id.tvSinPublicadas).run {
            text = aviso
            isVisible = sinTarjetas && aviso != null
        }
        cabecera.findViewById<View>(R.id.btnReintentarPublicadas).isVisible = sinTarjetas && conReintentar
    }

    // ---------- Mis motos ----------

    private fun cargarMotos() {
        val sesion = sessionManager
        val token = sesion.obtenerToken() ?: return
        if (contenedorMotos.childCount == 0) ponerEsqueleto(sesion.obtenerMotos().orEmpty().size)
        RetrofitClient.api.obtenerMotos("Bearer $token").enqueue(object : Callback<List<MotoResponse>> {
            override fun onResponse(call: Call<List<MotoResponse>>, response: Response<List<MotoResponse>>) {
                if (view == null) return
                val lista = response.body()
                if (!response.isSuccessful || lista == null) {
                    errorMotos()
                    return
                }
                // De paso se refrescan los dispositivos propios (para conectar solo a ellos)
                sesion.guardarDispositivos(lista.mapNotNull { it.dispositivoSerie }.toSet())
                sesion.guardarMotos(lista)
                pintarMotos(lista)
            }

            override fun onFailure(call: Call<List<MotoResponse>>, t: Throwable) {
                if (view != null) errorMotos()
            }
        })
    }

    private fun pintarMotos(lista: List<MotoResponse>) {
        btnReintentar.isVisible = false
        tvMotosVacio.isVisible = lista.isEmpty()
        tvMotosVacio.text = "Añade tu moto para ver sus kilómetros y vincular un dispositivo Trackify."
        contenedorMotos.removeAllViews()
        lista.forEach { moto ->
            val fila = layoutInflater.inflate(R.layout.item_moto, contenedorMotos, false)
            fila.findViewById<TextView>(R.id.tvMotoNombre).text = moto.nombre
            fila.findViewById<TextView>(R.id.tvMotoDetalle).apply {
                text = MotoFormato.resumen(moto)
                isVisible = text.isNotEmpty()
            }
            fila.findViewById<TextView>(R.id.tvMotoDispositivo).apply {
                isVisible = moto.dispositivoSerie != null
                text = moto.dispositivoSerie?.let(ConexionBle::nombreBle)
            }
            MotoFormato.cargarFoto(
                fila.findViewById(R.id.ivMotoFoto), fila.findViewById(R.id.ivMotoPlaceholder), moto.fotoURL
            )
            fila.setOnClickListener { motoLauncher.launch(MotoDetalleActivity.intent(requireContext(), moto.id)) }
            contenedorMotos.addView(fila)
        }
    }

    /** La silueta de las motos que había la última vez; sin ninguna, nada que guardar. */
    private fun ponerEsqueleto(cuantas: Int) {
        tvMotosVacio.isVisible = false
        btnReintentar.isVisible = false
        repeat(cuantas) {
            val esqueleto = Esqueleto(requireContext())
            layoutInflater.inflate(R.layout.esqueleto_moto, esqueleto)
            contenedorMotos.addView(esqueleto)
            esqueleto.mostrar()
        }
    }

    /** Si ya hay motos en pantalla se dejan como están. */
    private fun errorMotos() {
        if (contenedorMotos.getChildAt(0) is Esqueleto) contenedorMotos.removeAllViews()
        if (contenedorMotos.childCount > 0) return
        tvMotosVacio.text = "No se pudieron cargar tus motos. Revisa tu conexión."
        tvMotosVacio.isVisible = true
        btnReintentar.isVisible = true
    }

    // ---------- Piloto ----------

    private var pidiendoPerfil: Call<DatosPerfil>? = null

    /** Lo que se haya cambiado en la web. Sin conexión se queda lo último que se supo. */
    private fun cargarPerfil() {
        val token = sessionManager.obtenerToken() ?: return
        pidiendoPerfil?.cancel()
        pidiendoPerfil = RetrofitClient.api.obtenerPerfil("Bearer $token").also { llamada ->
            llamada.responder(requireActivity(), alFallar = {}) { perfil ->
                if (perfil == null || view == null || perfil == sessionManager.obtenerPerfil()) return@responder
                sessionManager.guardarPerfil(perfil)
                refrescarDatosEnPantalla()
            }
        }
    }

    private fun abrirEditarPerfil() {
        // Si llegaran después de guardar, dejarían aquí lo de antes
        pidiendoPerfil?.cancel()
        pidiendoComunidad?.cancel()
        editarPerfilLauncher.launch(Intent(requireContext(), EditarPerfilActivity::class.java))
    }

    private fun refrescarDatosEnPantalla() {
        if (view == null) return
        val datos = sessionManager.obtenerPerfil()
        cabecera.pintarPersona(
            datos.nombre.ifBlank { sessionManager.nombreUsuario() ?: "Sin nombre" }, datos.pais, datos.biografia, datos.fotoURL
        )
    }
}

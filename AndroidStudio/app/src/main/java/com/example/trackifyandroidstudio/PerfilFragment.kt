package com.example.trackifyandroidstudio

import android.view.ViewGroup
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.google.android.material.snackbar.Snackbar
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/** El piloto y sus motos. */
class PerfilFragment : Fragment(R.layout.fragment_perfil) {

    private lateinit var sessionManager: SessionManager
    private lateinit var rootView: View
    private lateinit var tvIniciales: TextView
    private lateinit var ivAvatar: ImageView
    private lateinit var tvNombre: TextView
    private lateinit var tvPais: TextView
    private lateinit var tvBio: TextView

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
        tvIniciales = view.findViewById(R.id.tvInicialesPiloto)
        ivAvatar = view.findViewById(R.id.ivAvatarPerfil)
        tvNombre = view.findViewById(R.id.tvNombrePiloto)
        tvPais = view.findViewById(R.id.tvPaisPiloto)
        tvBio = view.findViewById(R.id.tvBioPiloto)

        refrescarDatosEnPantalla()

        view.findViewById<View>(R.id.btnEditarPerfil).setOnClickListener { abrirEditarPerfil() }
        view.findViewById<View>(R.id.cardAvatarPerfil).setOnClickListener { abrirEditarPerfil() }
        view.findViewById<View>(R.id.btnAjustes).setOnClickListener {
            startActivity(Intent(requireContext(), AjustesActivity::class.java))
        }

        contenedorMotos = view.findViewById(R.id.contenedorMotos)
        tvMotosVacio = view.findViewById(R.id.tvMotosVacio)
        btnReintentar = view.findViewById(R.id.btnReintentarMotos)
        btnReintentar.setOnClickListener { cargarMotos() }
        view.findViewById<View>(R.id.btnAnadirMoto).setOnClickListener {
            motoLauncher.launch(Intent(requireContext(), MotoFormActivity::class.java))
        }
        cargarComunidad()
        cargarMotos() // aunque aún no se vea: al entrar la primera vez ya están
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) view?.let(::animarEntrada)
        if (!hidden && view != null) {
            cargarComunidad()
            refrescarDatosEnPantalla()
            cargarPerfil()
            cargarMotos()
        }
    }

    /** También al volver de una lista de seguidores o de Ajustes, donde se puede entrar o salir. */
    override fun onResume() {
        super.onResume()
        if (isHidden) return
        cargarComunidad()
        cargarPerfil()
    }

    // ---------- Comunidad ----------

    /** Solo para quien está en la comunidad. Si no se puede cargar, se queda lo que hubiera: no es lo principal de Perfil. */
    private fun cargarComunidad() {
        val vista = view ?: return
        val fila = vista.findViewById<View>(R.id.filaComunidad)
        val nombreUsuario = sessionManager.nombreUsuario()
        vista.findViewById<TextView>(R.id.tvUsuarioPiloto).apply {
            isVisible = nombreUsuario != null
            text = "@$nombreUsuario"
        }
        if (nombreUsuario == null) {
            fila.isVisible = false
            return
        }
        RetrofitClient.comunidad.perfil(nombreUsuario).responder(requireActivity(), alFallar = {}) { perfil ->
            if (perfil == null || view == null) return@responder
            fila.isVisible = true
            fila.pintarComunidad(perfil) { startActivity(PerfilMoteroActivity.intent(requireContext(), nombreUsuario)) }
        }
    }

    // ---------- Mis motos ----------

    /**
     * Entra en dos golpes, quién eres y tus motos, para que dure como las demás pestañas. El título se queda
     * quieto, igual que en ellas, y recargar las motos no corta la animación porque se mueve su contenedor.
     */
    private fun animarEntrada(vista: View) {
        val contenedor = vista.findViewById<View>(R.id.contenedorMotos).parent as ViewGroup
        val primeraDeMotos = contenedor.indexOfChild(vista.findViewById(R.id.tvMotosVacio)) - 1
        val bloques = (0 until contenedor.childCount).map(contenedor::getChildAt)
        Animaciones.entradaEscalonada(bloques.subList(1, primeraDeMotos), retrasoInicial = 40L, paso = 0L, subida = 32f)
        Animaciones.entradaEscalonada(bloques.drop(primeraDeMotos), retrasoInicial = 100L, paso = 0L, subida = 32f)
    }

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
        pidiendoPerfil?.cancel() // si llegara después de guardar, dejaría aquí lo de antes
        editarPerfilLauncher.launch(Intent(requireContext(), EditarPerfilActivity::class.java))
    }

    private fun refrescarDatosEnPantalla() {
        if (view == null) return
        val nombre = sessionManager.obtenerNombre()
        val email = sessionManager.obtenerEmail()
        val pais = sessionManager.obtenerPais()
        val bio = sessionManager.obtenerBiografia()
        val fotoUri = sessionManager.obtenerFotoUri()

        tvNombre.text = nombre.ifBlank { "Sin nombre" }

        tvPais.text = pais
        tvPais.isVisible = pais.isNotBlank()

        tvBio.text = bio
        tvBio.isVisible = bio.isNotBlank()

        if (fotoUri.isNotEmpty()) {
            ivAvatar.visibility = View.VISIBLE
            tvIniciales.visibility = View.GONE
            FotoPerfilHelper.cargarEn(ivAvatar, fotoUri) { mostrarIniciales(nombre, email) }
        } else {
            mostrarIniciales(nombre, email)
        }
    }

    private fun mostrarIniciales(nombre: String, email: String) {
        ivAvatar.visibility = View.GONE
        tvIniciales.visibility = View.VISIBLE
        val base = nombre.ifBlank { email }
        tvIniciales.text = base.trim().firstOrNull()?.uppercase() ?: "P"
    }
}

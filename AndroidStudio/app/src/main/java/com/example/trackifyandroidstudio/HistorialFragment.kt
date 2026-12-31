package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.work.WorkInfo
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.google.android.material.R as M
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.time.Instant
import java.time.ZoneOffset

/** Primer y último día elegidos en el calendario. */
private typealias RangoMs = androidx.core.util.Pair<Long, Long>

class HistorialFragment : Fragment(R.layout.fragment_historial) {

    private lateinit var rootView: View
    private lateinit var recargar: SwipeRefreshLayout
    private lateinit var esqueleto: Esqueleto
    private lateinit var rvRutas: RecyclerView
    private lateinit var estado: View
    private lateinit var layoutFiltros: View
    private lateinit var etBuscar: TextInputEditText
    private lateinit var btnFiltros: MaterialButton
    private lateinit var tvCuantas: TextView
    /** Las rutas que ya se ven, para no repintar (y cortar la animación) si no ha cambiado nada. */
    private var pintadas: List<RutaResponse> = emptyList()
    private var pintadasConCandado = false
    private var pintadasConFiltro = FiltroRutas()
    private var porAnimar = true

    private lateinit var avisoPendientes: View
    private var hojaPendientes: HojaPendientes? = null
    private var pendientes: List<RutaPendiente> = emptyList()
    private var subiendo = false

    private var todas: List<RutaResponse> = emptyList()
    private var filtro = FiltroRutas()

    private val detalleRutaLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK) {
            cargarRutas()
            resultado.data?.getStringExtra(RutaDetalleActivity.EXTRA_MENSAJE)?.let { mensaje ->
                Snackbar.make(rootView, mensaje, Snackbar.LENGTH_SHORT).encimaDeLaBarra(activity).show()
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        rootView = view.findViewById(R.id.rootHistorial)
        recargar = view.findViewById(R.id.recargarRutas)
        esqueleto = view.findViewById(R.id.esqueletoRutas)
        rvRutas = view.findViewById(R.id.rvRutas)
        estado = view.findViewById(R.id.estadoRutas)

        rvRutas.layoutManager = LinearLayoutManager(requireContext())
        recargar.setColorSchemeColors(MaterialColors.getColor(recargar, M.attr.colorOnSurface))
        recargar.setProgressBackgroundColorSchemeColor(MaterialColors.getColor(recargar, M.attr.colorSurfaceContainer))
        recargar.setOnRefreshListener { cargarRutas() }

        @Suppress("DEPRECATION")
        (savedInstanceState?.getSerializable(CLAVE_FILTRO) as? FiltroRutas)?.let { filtro = it }
        prepararFiltros(view)
        prepararPendientes(view)

        cargarRutas()
    }

    override fun onResume() {
        super.onResume()
        pintarLista() // desde el detalle se puede entrar en la comunidad; si nada ha cambiado, no repinta
    }

    // ---------- Rutas sin subir ----------

    private fun prepararPendientes(view: View) {
        avisoPendientes = view.findViewById(R.id.avisoPendientes)
        avisoPendientes.setOnClickListener {
            hojaPendientes = HojaPendientes(requireContext(), alCambiar = ::pintarPendientes).also { it.abrir() }
        }
        view.findViewById<View>(R.id.btnSubirPendientes).setOnClickListener {
            RutasPendientes.subir(requireContext())
            if (!RutasPendientes.hayInternet(requireContext())) {
                Snackbar.make(rootView, "No hay internet. Se subirá sola cuando vuelva.", Snackbar.LENGTH_LONG)
                    .encimaDeLaBarra(activity).show()
            }
        }
        RutasPendientes.estado(requireContext()).observe(viewLifecycleOwner) { trabajos ->
            subiendo = trabajos.any { it.state == WorkInfo.State.RUNNING }
            val antes = pendientes
            pintarPendientes()
            hojaPendientes?.pintar()
            // La que se ha subido ya sale en la lista, aunque siga pendiente de fotos o de publicar
            if (antes.any { it !in pendientes }) cargarRutas()
        }
    }

    private fun pintarPendientes() {
        val rutas = RutasPendientes.lista(context ?: return)
        pendientes = rutas
        val textos = textoPendientes(rutas)
        avisoPendientes.isVisible = textos != null
        if (textos == null) return
        avisoPendientes.findViewById<TextView>(R.id.tvPendientesTitulo).text = textos.first
        avisoPendientes.findViewById<TextView>(R.id.tvPendientesTexto).text = if (subiendo) "Subiendo…" else textos.second
        avisoPendientes.findViewById<View>(R.id.btnSubirPendientes).isVisible = !subiendo && rutas.any { it.enMarcha }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putSerializable(CLAVE_FILTRO, filtro)
    }

    // ---------- Buscar y filtrar ----------

    private fun prepararFiltros(view: View) {
        layoutFiltros = view.findViewById(R.id.layoutFiltros)
        etBuscar = view.findViewById(R.id.etBuscarRuta)
        btnFiltros = view.findViewById(R.id.btnFiltros)
        tvCuantas = view.findViewById(R.id.tvCuantasRutas)

        etBuscar.doAfterTextChanged { texto ->
            if (texto.toString() != filtro.texto) filtrar(filtro.copy(texto = texto.toString()))
        }
        // La lupa del teclado solo lo cierra: la lista ya se ha ido filtrando al escribir
        etBuscar.setOnEditorActionListener { _, _, _ -> cerrarTeclado(); true }

        btnFiltros.setOnClickListener {
            cerrarTeclado()
            HojaFiltros(requireContext(), todas, filtro, alCambiar = ::filtrar, alElegirFechas = ::elegirFechas).abrir()
        }

        // Si Android rehace la pantalla con el calendario abierto, se le vuelve a escuchar
        @Suppress("UNCHECKED_CAST")
        (childFragmentManager.findFragmentByTag(CALENDARIO) as? MaterialDatePicker<RangoMs>)?.let { escuchar(it) }
    }

    private fun elegirFechas() {
        // Sin días futuros, y abre por el mes actual
        val hoy = MaterialDatePicker.todayInUtcMilliseconds()
        val limites = CalendarConstraints.Builder()
            .setEnd(hoy).setOpenAt(hoy).setValidator(DateValidatorPointBackward.now()).build()
        val calendario = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText("Rutas entre estas fechas").setCalendarConstraints(limites).build()
        escuchar(calendario)
        calendario.show(childFragmentManager, CALENDARIO)
    }

    private fun escuchar(calendario: MaterialDatePicker<RangoMs>) {
        calendario.addOnPositiveButtonClickListener { rango ->
            filtrar(filtro.copy(desde = fechaApi(rango.first), hasta = fechaApi(rango.second)))
        }
    }

    /** El calendario da las fechas como medianoche en UTC. */
    private fun fechaApi(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()

    private fun limpiarFiltros() {
        filtro = FiltroRutas()
        etBuscar.setText("")
        cerrarTeclado()
        pintarLista()
    }

    private fun cerrarTeclado() {
        etBuscar.clearFocus()
        ViewCompat.getWindowInsetsController(etBuscar)?.hide(WindowInsetsCompat.Type.ime())
    }

    private fun filtrar(nuevo: FiltroRutas) {
        filtro = nuevo
        pintarLista()
    }

    private fun pintarFiltros(cuantas: Int) {
        val puestos = filtro.puestos
        btnFiltros.text = if (puestos == 0) "" else "$puestos"
        // Sin filtros no se reserva hueco para el número: el icono queda centrado
        btnFiltros.iconPadding = if (puestos == 0) 0 else (6 * resources.displayMetrics.density).toInt()
        btnFiltros.contentDescription = when (puestos) {
            0 -> "Filtrar y ordenar"
            1 -> "Filtrar y ordenar, 1 filtro activo"
            else -> "Filtrar y ordenar, $puestos filtros activos"
        }
        tvCuantas.isVisible = filtro.filtra
        tvCuantas.text = "$cuantas de ${todas.size} rutas"
    }

    // ---------- Lista ----------

    fun recargarSiExiste() {
        if (isAdded) {
            if (view != null) pintarPendientes()
            cargarRutas()
        }
    }

    private fun cargarRutas() {
        val ctx = context ?: return
        val token = SessionManager(ctx).obtenerToken() ?: ""

        // Sin lista que enseñar, la silueta; si ya hay una, se queda a la vista mientras tanto
        if (rvRutas.adapter == null) {
            estado.isVisible = false
            esqueleto.mostrar()
        } else {
            recargar.isRefreshing = true
        }

        RetrofitClient.api.obtenerMisRutas("Bearer $token").enqueue(object : Callback<List<RutaResponse>> {
            override fun onResponse(call: Call<List<RutaResponse>>, response: Response<List<RutaResponse>>) {
                if (!isAdded) return
                recargar.isRefreshing = false
                esqueleto.ocultar()

                val lista = response.body()
                when {
                    !response.isSuccessful || lista == null -> mostrarError()
                    lista.isEmpty() -> mostrarVacio()
                    else -> mostrarRutas(lista)
                }
            }

            override fun onFailure(call: Call<List<RutaResponse>>, t: Throwable) {
                if (!isAdded) return
                recargar.isRefreshing = false
                esqueleto.ocultar()
                mostrarError()
            }
        })
    }

    private fun mostrarRutas(lista: List<RutaResponse>) {
        todas = lista
        layoutFiltros.visibility = View.VISIBLE
        // La moto elegida puede haberse quedado sin rutas (o borrado) desde la última carga
        if (lista.none { it.motoId == filtro.motoId }) filtro = filtro.copy(motoId = null)
        pintarLista()
    }

    private fun pintarLista() {
        if (todas.isEmpty()) return
        val lista = filtro.aplicar(todas)
        pintarFiltros(lista.size)
        if (lista.isEmpty()) {
            mostrarEstado(
                R.drawable.ic_search, "Ninguna ruta con esos filtros",
                "Prueba con otras fechas u otro nombre.", "Quitar filtros"
            ) { limpiarFiltros() }
            return
        }
        estado.isVisible = false
        rvRutas.visibility = View.VISIBLE
        val conCandado = SessionManager(requireContext()).enComunidad()
        val mismoFiltro = filtro == pintadasConFiltro
        pintadasConFiltro = filtro
        if (rvRutas.adapter != null && lista == pintadas && conCandado == pintadasConCandado) return
        // Con el mismo filtro es la misma lista puesta al día: se queda por donde iba. Con otro, vuelve arriba
        val sitio = if (rvRutas.adapter != null && mismoFiltro) rvRutas.layoutManager?.onSaveInstanceState() else null
        pintadas = lista
        pintadasConCandado = conCandado
        rvRutas.adapter = RutaAdapter(lista, conMoto = FiltroRutas.motos(todas).size > 1, conCandado = conCandado) { rutaSeleccionada ->
            val intent = Intent(requireContext(), RutaDetalleActivity::class.java).apply {
                putExtra(RutaDetalleActivity.EXTRA_RUTA, rutaSeleccionada)
            }
            detalleRutaLauncher.launch(intent)
        }
        sitio?.let { rvRutas.layoutManager?.onRestoreInstanceState(it) }
        if (porAnimar && !isHidden) animarLista()
    }

    private fun animarLista() {
        porAnimar = false
        rvRutas.post { if (view != null) Animaciones.cascada(rvRutas) }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (hidden) porAnimar = true
        else if (view != null && rvRutas.adapter != null) animarLista()
    }

    private fun mostrarVacio() {
        sinRutas()
        mostrarEstado(
            R.drawable.ic_routes, "Aún no tienes rutas",
            "Cuando grabes y guardes una salida, aparecerá aquí.", "Iniciar mi primera ruta"
        ) { (activity as? MainActivity)?.irAGrabar() }
    }

    private fun mostrarError() {
        sinRutas()
        mostrarEstado(
            R.drawable.ic_cloud_off, "No se pudieron cargar tus rutas",
            "Revisa tu conexión.", "Reintentar"
        ) { cargarRutas() }
    }

    private fun sinRutas() {
        todas = emptyList()
        layoutFiltros.visibility = View.GONE
        tvCuantas.isVisible = false
    }

    private fun mostrarEstado(icono: Int, titulo: String, texto: String, boton: String, alPulsar: () -> Unit) {
        rvRutas.adapter = null
        rvRutas.visibility = View.GONE
        estado.pintarEstado(icono, titulo, texto, boton, alPulsar)
    }

    private companion object {
        const val CLAVE_FILTRO = "filtro"
        const val CALENDARIO = "calendario"
    }
}

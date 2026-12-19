package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Primer y último día elegidos en el calendario. */
private typealias RangoMs = androidx.core.util.Pair<Long, Long>

class HistorialFragment : Fragment(R.layout.fragment_historial) {

    private lateinit var rootView: View
    private lateinit var topAppBar: MaterialToolbar
    private lateinit var progressHistorial: LinearProgressIndicator
    private lateinit var rvRutas: RecyclerView
    private lateinit var layoutEstadoVacio: LinearLayout
    private lateinit var ivEstado: ImageView
    private lateinit var tvTituloEstado: TextView
    private lateinit var tvEstadoHistorial: TextView
    private lateinit var btnAccionEstado: MaterialButton
    private lateinit var layoutFiltros: View
    private lateinit var etBuscar: TextInputEditText
    private lateinit var chipOrden: Chip
    private lateinit var chipFechas: Chip
    private lateinit var chipMoto: Chip
    private lateinit var chipOrigen: Chip
    private lateinit var chipLimpiar: Chip
    private var yaAnimado = false

    private var todas: List<RutaResponse> = emptyList()
    private var filtro = FiltroRutas()

    private val detalleRutaLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK) {
            cargarRutas()
            resultado.data?.getStringExtra(RutaDetalleActivity.EXTRA_MENSAJE)?.let { mensaje ->
                Snackbar.make(rootView, mensaje, Snackbar.LENGTH_SHORT).show()
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        rootView = view.findViewById(R.id.rootHistorial)
        topAppBar = view.findViewById(R.id.topAppBarHistorial)
        progressHistorial = view.findViewById(R.id.progressHistorial)
        rvRutas = view.findViewById(R.id.rvRutas)
        layoutEstadoVacio = view.findViewById(R.id.layoutEstadoVacio)
        ivEstado = view.findViewById(R.id.ivEstadoHistorial)
        tvTituloEstado = view.findViewById(R.id.tvTituloEstadoHistorial)
        tvEstadoHistorial = view.findViewById(R.id.tvEstadoHistorial)
        btnAccionEstado = view.findViewById(R.id.btnAccionEstadoHistorial)

        rvRutas.layoutManager = LinearLayoutManager(requireContext())

        view.findViewById<MaterialButton>(R.id.btnRecargarRutas).setOnClickListener {
            cargarRutas()
        }

        @Suppress("DEPRECATION")
        (savedInstanceState?.getSerializable(CLAVE_FILTRO) as? FiltroRutas)?.let { filtro = it }
        prepararFiltros(view)

        cargarRutas()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putSerializable(CLAVE_FILTRO, filtro)
    }

    // ---------- Buscar y filtrar ----------

    private fun prepararFiltros(view: View) {
        layoutFiltros = view.findViewById(R.id.layoutFiltros)
        etBuscar = view.findViewById(R.id.etBuscarRuta)
        chipOrden = view.findViewById(R.id.chipOrden)
        chipFechas = view.findViewById(R.id.chipFechas)
        chipMoto = view.findViewById(R.id.chipMoto)
        chipOrigen = view.findViewById(R.id.chipOrigen)
        chipLimpiar = view.findViewById(R.id.chipLimpiar)

        etBuscar.doAfterTextChanged { texto ->
            if (texto.toString() != filtro.texto) filtrar(filtro.copy(texto = texto.toString()))
        }
        // La lupa del teclado solo lo cierra: la lista ya se ha ido filtrando al escribir
        etBuscar.setOnEditorActionListener { _, _, _ -> cerrarTeclado(); true }

        chipOrden.alDesplegar(
            opciones = { OrdenRutas.entries.map { it to it.texto } },
            elegida = { filtro.orden },
            alElegir = { filtrar(filtro.copy(orden = it)) }
        )
        chipMoto.alDesplegar(
            opciones = { listOf<Pair<Long?, String>>(null to "Todas las motos") + FiltroRutas.motos(todas) },
            elegida = { filtro.motoId },
            alElegir = { filtrar(filtro.copy(motoId = it)) }
        )
        chipOrigen.alDesplegar(
            opciones = {
                listOf(null to "Todas", Origen.MOVIL to "Con el móvil", Origen.DISPOSITIVO to "Con el dispositivo")
            },
            elegida = { filtro.origen },
            alElegir = { filtrar(filtro.copy(origen = it)) }
        )
        chipFechas.alDesplegar(
            opciones = { OpcionFechas.entries.map { it to it.texto } },
            elegida = { opcionFechas() },
            alElegir = { opcion ->
                if (opcion == OpcionFechas.ELEGIR) elegirFechas()
                else filtrar(filtro.copy(desde = opcion.desde(), hasta = null))
            }
        )
        chipLimpiar.setOnClickListener { limpiarFiltros() }

        // Si Android rehace la pantalla con el calendario abierto, se le vuelve a escuchar
        @Suppress("UNCHECKED_CAST")
        (childFragmentManager.findFragmentByTag(CALENDARIO) as? MaterialDatePicker<RangoMs>)?.let { escuchar(it) }
    }

    private enum class OpcionFechas(val texto: String) {
        SIEMPRE("Cualquier fecha"), DIAS_7("Últimos 7 días"), DIAS_30("Últimos 30 días"),
        MESES_3("Últimos 3 meses"), UN_ANIO("Último año"), ELEGIR("Elegir fechas…");

        /** Primer día que entra (hoy cuenta como uno), como en la API. */
        fun desde(): String? = when (this) {
            DIAS_7 -> LocalDate.now().minusDays(6).toString()
            DIAS_30 -> LocalDate.now().minusDays(29).toString()
            MESES_3 -> LocalDate.now().minusMonths(3).toString()
            UN_ANIO -> LocalDate.now().minusYears(1).toString()
            else -> null
        }
    }

    private fun opcionFechas(): OpcionFechas = when {
        filtro.desde == null && filtro.hasta == null -> OpcionFechas.SIEMPRE
        filtro.hasta != null -> OpcionFechas.ELEGIR
        else -> OpcionFechas.entries.firstOrNull { it.desde() == filtro.desde } ?: OpcionFechas.ELEGIR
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

    private fun pintarChips(motos: List<Pair<Long, String>>) {
        chipOrden.text = filtro.orden.texto
        chipOrden.isChecked = filtro.orden != OrdenRutas.RECIENTES
        chipMoto.isVisible = motos.size > 1 || filtro.motoId != null
        chipMoto.text = motos.firstOrNull { it.first == filtro.motoId }?.second ?: "Moto"
        chipMoto.isChecked = filtro.motoId != null
        chipOrigen.text = when (filtro.origen) {
            Origen.MOVIL -> "Con el móvil"
            Origen.DISPOSITIVO -> "Con el dispositivo"
            null -> "Grabada con"
        }
        chipOrigen.isChecked = filtro.origen != null
        val opcion = opcionFechas()
        chipFechas.text = when (opcion) {
            OpcionFechas.SIEMPRE -> "Fechas"
            OpcionFechas.ELEGIR ->
                listOfNotNull(filtro.desde, filtro.hasta).distinct().joinToString(" – ") { Formato.fecha(it) }
            else -> opcion.texto
        }
        chipFechas.isChecked = opcion != OpcionFechas.SIEMPRE
        chipLimpiar.isVisible = filtro != FiltroRutas()
    }

    // ---------- Lista ----------

    fun recargarSiExiste() {
        if (isAdded) {
            cargarRutas()
        }
    }

    private fun cargarRutas() {
        val ctx = context ?: return
        val token = SessionManager(ctx).obtenerToken() ?: ""

        // Estado: cargando (la lista anterior se mantiene visible mientras tanto)
        progressHistorial.visibility = View.VISIBLE
        if (rvRutas.adapter == null) layoutEstadoVacio.visibility = View.GONE

        RetrofitClient.api.obtenerMisRutas("Bearer $token").enqueue(object : Callback<List<RutaResponse>> {
            override fun onResponse(call: Call<List<RutaResponse>>, response: Response<List<RutaResponse>>) {
                if (!isAdded) return
                progressHistorial.visibility = View.GONE

                val lista = response.body()
                when {
                    !response.isSuccessful || lista == null -> mostrarError()
                    lista.isEmpty() -> mostrarVacio()
                    else -> mostrarRutas(lista)
                }
            }

            override fun onFailure(call: Call<List<RutaResponse>>, t: Throwable) {
                if (!isAdded) return
                progressHistorial.visibility = View.GONE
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
        pintarChips(FiltroRutas.motos(todas))
        val lista = filtro.aplicar(todas)
        val total = if (todas.size == 1) "1 ruta" else "${todas.size} rutas"
        topAppBar.subtitle = if (filtro.filtra) "${lista.size} de $total" else total
        if (lista.isEmpty()) {
            mostrarEstado(
                R.drawable.ic_search, "Ninguna ruta con esos filtros",
                "Prueba con otras fechas u otro nombre.", "Limpiar"
            ) { limpiarFiltros() }
            return
        }
        layoutEstadoVacio.visibility = View.GONE
        rvRutas.visibility = View.VISIBLE
        // Las tarjetas entran escalonadas solo la primera vez, no en cada recarga
        val primeraCarga = !yaAnimado
        yaAnimado = true
        rvRutas.adapter = RutaAdapter(lista, animarEntrada = primeraCarga) { rutaSeleccionada ->
            val intent = Intent(requireContext(), RutaDetalleActivity::class.java).apply {
                putExtra(RutaDetalleActivity.EXTRA_RUTA, rutaSeleccionada)
            }
            detalleRutaLauncher.launch(intent)
        }
    }

    private fun mostrarVacio() {
        sinRutas()
        mostrarEstado(
            R.drawable.ic_routes, "Aún no tienes rutas",
            "Cuando grabes y guardes una salida, aparecerá aquí.", "Iniciar mi primera ruta"
        ) { (activity as? MainActivity)?.irATelemetria() }
    }

    private fun mostrarError() {
        sinRutas()
        mostrarEstado(
            R.drawable.ic_cloud_off, "No se pudieron cargar tus rutas",
            "Comprueba tu conexión a internet e inténtalo de nuevo.", "Reintentar"
        ) { cargarRutas() }
    }

    private fun sinRutas() {
        todas = emptyList()
        topAppBar.subtitle = null
        layoutFiltros.visibility = View.GONE
    }

    private fun mostrarEstado(icono: Int, titulo: String, texto: String, boton: String, alPulsar: () -> Unit) {
        rvRutas.adapter = null
        rvRutas.visibility = View.GONE
        ivEstado.setImageResource(icono)
        tvTituloEstado.text = titulo
        tvEstadoHistorial.text = texto
        btnAccionEstado.text = boton
        btnAccionEstado.setOnClickListener { alPulsar() }
        Animaciones.mostrar(layoutEstadoVacio, true)
    }

    private companion object {
        const val CLAVE_FILTRO = "filtro"
        const val CALENDARIO = "calendario"
    }
}

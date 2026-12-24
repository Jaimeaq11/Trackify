package com.example.trackifyandroidstudio

import android.widget.ImageView
import com.google.android.material.button.MaterialButtonToggleGroup
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/** Totales y récords del piloto, de siempre o de un año o mes. Se calculan en el móvil con el listado de rutas. */
class EstadisticasFragment : Fragment(R.layout.fragment_estadisticas) {

    private var rutas: List<RutaResponse>? = null
    private var periodoResumen = Periodo()
    private var periodoRecords = Periodo()
    /** El de la pestaña que se ve: cada una recuerda el suyo. */
    private var periodo
        get() = if (verRecords) periodoRecords else periodoResumen
        set(nuevo) {
            if (verRecords) periodoRecords = nuevo else periodoResumen = nuevo
        }
    /** Qué se ve: el resumen o los récords. */
    private var verRecords = false

    private lateinit var rootView: View
    private lateinit var progress: View
    private lateinit var contenido: View
    private lateinit var estado: View
    private lateinit var periodos: View
    private lateinit var selector: MaterialButtonToggleGroup
    private lateinit var chipTodo: Chip
    private lateinit var chipAnio: Chip
    private lateinit var chipMes: Chip
    private lateinit var records: LinearLayout

    private val detalleRutaLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK) {
            cargar()
            resultado.data?.getStringExtra(RutaDetalleActivity.EXTRA_MENSAJE)?.let {
                Snackbar.make(rootView, it, Snackbar.LENGTH_SHORT).encimaDeLaBarra(activity).show()
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        @Suppress("DEPRECATION")
        (savedInstanceState?.getSerializable(CLAVE_PERIODO) as? Periodo)?.let { periodoResumen = it }
        @Suppress("DEPRECATION")
        (savedInstanceState?.getSerializable(CLAVE_PERIODO_RECORDS) as? Periodo)?.let { periodoRecords = it }

        verRecords = savedInstanceState?.getBoolean(CLAVE_RECORDS) ?: false
        selector = view.findViewById(R.id.selectorDatos)
        selector.check(if (verRecords) R.id.btnDatosRecords else R.id.btnDatosResumen)
        selector.addOnButtonCheckedListener { _, boton, marcado ->
            if (marcado) {
                verRecords = boton == R.id.btnDatosRecords
                pintarPagina()
                if (rutas != null) {
                    pintar()
                    animarPagina()
                }
            }
        }
        view.findViewById<View>(R.id.cifraRutas).icono(R.drawable.ic_routes)
        view.findViewById<View>(R.id.cifraTiempo).icono(R.drawable.ic_reloj)
        view.findViewById<View>(R.id.cifraMedia).icono(R.drawable.ic_media)
        rootView = view.findViewById(R.id.rootEstadisticas)
        progress = view.findViewById(R.id.progressEstadisticas)
        contenido = view.findViewById(R.id.scrollEstadisticas)
        estado = view.findViewById(R.id.layoutEstadoEstadisticas)
        periodos = view.findViewById(R.id.layoutPeriodo)
        chipTodo = view.findViewById(R.id.chipTodo)
        chipAnio = view.findViewById(R.id.chipAnio)
        chipMes = view.findViewById(R.id.chipMes)
        records = view.findViewById(R.id.contenedorRecords)

        chipTodo.setOnClickListener { elegir(Periodo()) }
        chipAnio.alDesplegar(
            opciones = { Periodo.anios(rutas.orEmpty()).map { it to it.toString() } },
            elegida = { periodo.anio },
            alElegir = { elegir(Periodo(it)) }
        )
        chipMes.alDesplegar(
            opciones = {
                listOf<Pair<Int?, String>>(null to "Todo el año") +
                    Periodo.meses(rutas.orEmpty(), periodo.anio ?: 0).map { it to Formato.mes(it) }
            },
            elegida = { periodo.mes },
            alElegir = { elegir(periodo.copy(mes = it)) }
        )

        view.findViewById<GraficaKm>(R.id.graficaKm).alElegir = {
            view.findViewById<TextView>(R.id.tvGraficaValor).text = "${it.nombre} · ${Formato.distancia(it.km)}"
        }

        if (!isHidden) cargar()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden && view != null) {
            if (rutas?.isNotEmpty() == true) animarPagina()
            cargar() // por si se ha guardado o borrado alguna ruta
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putSerializable(CLAVE_PERIODO, periodoResumen)
        outState.putSerializable(CLAVE_PERIODO_RECORDS, periodoRecords)
        outState.putBoolean(CLAVE_RECORDS, verRecords)
    }

    private fun cargar() {
        val token = SessionManager(requireContext()).obtenerToken() ?: return
        progress.isVisible = true
        RetrofitClient.api.obtenerMisRutas("Bearer $token").enqueue(object : Callback<List<RutaResponse>> {
            override fun onResponse(call: Call<List<RutaResponse>>, response: Response<List<RutaResponse>>) {
                if (view == null) return
                progress.isVisible = false
                val lista = response.body()
                if (response.isSuccessful && lista != null) mostrar(lista) else mostrarError()
            }

            override fun onFailure(call: Call<List<RutaResponse>>, t: Throwable) {
                if (view == null) return
                progress.isVisible = false
                mostrarError()
            }
        })
    }

    private fun mostrar(lista: List<RutaResponse>) {
        // Sin cambios no se repinta: cortaría la animación de entrada
        if (lista == rutas && contenido.isVisible) return
        val primera = rutas == null
        rutas = lista
        // Si se borró la última ruta del periodo elegido, se vuelve a todo
        if (lista.none { periodoResumen.contiene(it.fecha) }) periodoResumen = Periodo()
        if (lista.none { periodoRecords.contiene(it.fecha) }) periodoRecords = Periodo()
        if (lista.isEmpty()) {
            mostrarEstado(
                R.drawable.ic_stats, "Aún no hay datos",
                "Cuando guardes tu primera ruta, aquí verás tus totales y récords.", "Iniciar mi primera ruta"
            ) { (activity as? MainActivity)?.irAGrabar() }
            return
        }
        estado.isVisible = false
        periodos.isVisible = true
        selector.isVisible = true
        pintarPagina()
        Animaciones.mostrar(contenido, true)
        pintar()
        if (primera) animarPagina()
    }

    /** Con datos ya en pantalla se dejan y solo se avisa. */
    private fun mostrarError() {
        if (!rutas.isNullOrEmpty()) {
            Snackbar.make(rootView, "No se pudieron actualizar tus datos", Snackbar.LENGTH_LONG)
                .setAction("Reintentar") { cargar() }.encimaDeLaBarra(activity).show()
            return
        }
        mostrarEstado(
            R.drawable.ic_cloud_off, "No se pudieron cargar tus datos",
            "Comprueba tu conexión a internet e inténtalo de nuevo.", "Reintentar"
        ) { cargar() }
    }

    private fun mostrarEstado(icono: Int, titulo: String, texto: String, boton: String, alPulsar: () -> Unit) {
        contenido.isVisible = false
        periodos.isVisible = false
        selector.isVisible = false
        estado.pintarEstado(icono, titulo, texto, boton, alPulsar)
    }

    private fun pintarPagina() {
        requireView().findViewById<View>(R.id.paginaResumen).isVisible = !verRecords
        requireView().findViewById<View>(R.id.paginaRecords).isVisible = verRecords
    }

    /** Las tarjetas de la pestaña en cascada; en el resumen, además, las barras crecen. */
    private fun animarPagina() {
        val vista = view ?: return
        val pagina = vista.findViewById<ViewGroup>(if (verRecords) R.id.paginaRecords else R.id.paginaResumen)
        Animaciones.cascada((0 until pagina.childCount).map { pagina.getChildAt(it) }.flatMap {
            if (it === records) (0 until records.childCount).map(records::getChildAt) else listOf(it)
        })
        if (!verRecords) vista.findViewById<GraficaKm>(R.id.graficaKm).crecer()
    }

    private fun View.icono(icono: Int) = findViewById<ImageView>(R.id.ivTotalIcono).setImageResource(icono)

    private fun elegir(nuevo: Periodo) {
        periodo = nuevo
        pintar()
    }

    private fun pintar() {
        chipTodo.isChecked = periodo.anio == null
        chipAnio.isChecked = periodo.anio != null
        chipAnio.text = periodo.anio?.toString() ?: "Año"
        chipMes.isVisible = periodo.anio != null
        chipMes.isChecked = periodo.mes != null
        chipMes.text = periodo.mes?.let { Formato.mes(it) } ?: "Mes"

        val e = EstadisticasRutas(rutas.orEmpty().filter { periodo.contiene(it.fecha) })
        Animaciones.contar(requireView().findViewById(R.id.tvKmTotal), e.distanciaKm) {
            conUnidadPequena(Formato.distancia(it))
        }
        cifra(R.id.cifraRutas, "Rutas", e.rutas.toString())
        val huboParadas = requireView().findViewById<View>(R.id.tarjetaTiempos).pintarTiempos(e.segundos, e.segundosTotales)
        requireView().findViewById<View>(R.id.cifraTiempo).isVisible = !huboParadas
        cifra(R.id.cifraTiempo, "En marcha", Formato.duracionCorta(e.segundos))
        cifra(R.id.cifraMedia, "Media por ruta", Formato.distancia(e.mediaKm))

        val barras = barrasKm(rutas.orEmpty(), periodo)
        requireView().findViewById<View>(R.id.seccionGrafica).isVisible = barras.any { it.km > 0 }
        requireView().findViewById<GraficaKm>(R.id.graficaKm).pintar(barras)

        val izquierda = requireView().findViewById<View>(R.id.recordIzquierda)
        val derecha = requireView().findViewById<View>(R.id.recordDerecha)
        val gradosIzquierda = e.izquierda?.inclinacionMaxIzquierda ?: 0.0
        val gradosDerecha = e.derecha?.inclinacionMaxDerecha ?: 0.0
        requireView().findViewById<ArcoRecords>(R.id.arcoRecords).pintar(gradosIzquierda, gradosDerecha)
        izquierda.pintarCifra("Izquierda", Formato.inclinacion(gradosIzquierda))
        derecha.pintarCifra("Derecha", Formato.inclinacion(gradosDerecha), View.TEXT_ALIGNMENT_VIEW_END)
        rutaDelLado(izquierda, e.izquierda)
        rutaDelLado(derecha, e.derecha)

        records.removeAllViews()
        record("Velocidad máxima", e.velocidad) { Formato.velocidad(it.velocidadMaxima) }
        record("Ruta más larga", e.masLarga) { Formato.distancia(it.distanciaKm) }
        record("Más tiempo en marcha", e.masTiempo) { Formato.tiempoTotal(it.duracionSegundos) }
    }

    private fun cifra(id: Int, nombre: String, valor: String) =
        requireView().findViewById<View>(id).pintarCifra(nombre, valor)

    private fun rutaDelLado(lado: View, ruta: RutaResponse?) {
        lado.findViewById<TextView>(R.id.tvLadoRuta).apply {
            text = ruta?.nombre ?: "Todavía sin datos"
            textAlignment = lado.findViewById<View>(R.id.tvCifraValor).textAlignment // pegada a su lado
        }
        if (ruta == null) lado.findViewById<TextView>(R.id.tvCifraValor).text = "—"
        lado.setOnClickListener { ruta?.let(::abrir) }
        lado.isClickable = ruta != null
    }

    private fun abrir(ruta: RutaResponse) {
        detalleRutaLauncher.launch(
            Intent(requireContext(), RutaDetalleActivity::class.java).putExtra(RutaDetalleActivity.EXTRA_RUTA, ruta)
        )
    }

    private fun record(nombre: String, ruta: RutaResponse?, valor: (RutaResponse) -> String) {
        val fila = layoutInflater.inflate(R.layout.item_record, records, false)
        fila.pintarCifra(nombre, ruta?.let(valor) ?: "—")
        fila.findViewById<TextView>(R.id.tvRecordRuta).text =
            ruta?.let { "${it.nombre}, ${Formato.fecha(it.fecha)}" } ?: "Todavía sin datos"
        fila.findViewById<TrazadaView>(R.id.trazadaRecord).pintar(leerTrazada(ruta?.trazada))
        fila.findViewById<View>(R.id.ivRecordAbrir).visibility = if (ruta == null) View.INVISIBLE else View.VISIBLE
        if (ruta != null) fila.setOnClickListener { abrir(ruta) }
        records.addView(fila)
    }

    private companion object {
        const val CLAVE_PERIODO = "periodo"
        const val CLAVE_RECORDS = "records"
        const val CLAVE_PERIODO_RECORDS = "periodoRecords"
    }
}

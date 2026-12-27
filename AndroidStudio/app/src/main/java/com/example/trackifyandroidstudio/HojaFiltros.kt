package com.example.trackifyandroidstudio

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isInvisible
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import java.time.LocalDate

enum class OpcionFechas(val texto: String) {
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

    companion object {
        fun de(filtro: FiltroRutas): OpcionFechas = when {
            filtro.desde == null && filtro.hasta == null -> SIEMPRE
            filtro.hasta != null -> ELEGIR
            else -> entries.firstOrNull { it.desde() == filtro.desde } ?: ELEGIR
        }
    }
}

/**
 * Orden y filtros de Rutas, todos a la vista. La lista de detrás cambia según se tocan;
 * el botón dice cuántas rutas quedan.
 */
class HojaFiltros(
    private val context: Context,
    private val rutas: List<RutaResponse>,
    private var filtro: FiltroRutas,
    private val alCambiar: (FiltroRutas) -> Unit,
    private val alElegirFechas: () -> Unit
) {
    private val hoja = BottomSheetDialog(context)
    private val vista = LayoutInflater.from(context).inflate(R.layout.hoja_filtros, null)
    private val grupos: LinearLayout = vista.findViewById(R.id.gruposFiltros)
    private val btnVer: MaterialButton = vista.findViewById(R.id.btnVerRutas)
    private val btnQuitar: MaterialButton = vista.findViewById(R.id.btnQuitarFiltros)

    fun abrir() {
        btnVer.setOnClickListener { hoja.dismiss() }
        btnQuitar.setOnClickListener {
            cambiar(FiltroRutas(texto = filtro.texto))
            pintarGrupos()
        }
        pintarGrupos()
        hoja.setContentView(vista)
        hoja.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        hoja.behavior.skipCollapsed = true
        hoja.show()
    }

    private fun pintarGrupos() {
        grupos.removeAllViews()
        grupo("Ordenar por", OrdenRutas.entries.map { it to it.texto }, filtro.orden) { cambiar(filtro.copy(orden = it)) }
        grupo("Fechas", OpcionFechas.entries.map { it to textoFechas(it) }, OpcionFechas.de(filtro)) {
            if (it == OpcionFechas.ELEGIR) {
                hoja.dismiss()
                alElegirFechas()
            } else {
                cambiar(filtro.copy(desde = it.desde(), hasta = null))
            }
        }
        val motos = FiltroRutas.motos(rutas)
        if (motos.size > 1 || filtro.motoId != null) {
            grupo("Moto", listOf<Pair<Long?, String>>(null to "Todas") + motos, filtro.motoId) {
                cambiar(filtro.copy(motoId = it))
            }
        }
        grupo(
            "Grabada con",
            listOf(null to "Las dos", Origen.MOVIL to "Móvil", Origen.DISPOSITIVO to "Dispositivo"),
            filtro.origen
        ) { cambiar(filtro.copy(origen = it)) }
        pintarBotones()
    }

    /** Con unas fechas ya elegidas en el calendario, el chip dice cuáles. */
    private fun textoFechas(opcion: OpcionFechas): String =
        if (opcion != OpcionFechas.ELEGIR || OpcionFechas.de(filtro) != OpcionFechas.ELEGIR) opcion.texto
        else listOfNotNull(filtro.desde, filtro.hasta).distinct().joinToString(" – ") { Formato.fecha(it) }

    private fun cambiar(nuevo: FiltroRutas) {
        filtro = nuevo
        alCambiar(nuevo)
        pintarBotones()
    }

    private fun pintarBotones() {
        val quedan = filtro.aplicar(rutas).size
        btnVer.text = if (quedan == 1) "Ver 1 ruta" else "Ver $quedan rutas"
        // Sin filtros no hay nada que quitar: se esconde guardando su hueco, para que nada se mueva
        btnQuitar.isInvisible = filtro.puestos == 0
    }

    private fun <T> grupo(titulo: String, opciones: List<Pair<T, String>>, elegida: T, alElegir: (T) -> Unit) {
        val dp = context.resources.displayMetrics.density
        grupos.addView(TextView(context).apply {
            text = titulo
            setTextAppearance(R.style.TextAppearance_Trackify_Seccion)
            setPadding(0, (20 * dp).toInt(), 0, (8 * dp).toInt())
        })
        val chips = ChipGroup(context).apply {
            isSingleSelection = true
            isSelectionRequired = true
            chipSpacingHorizontal = (8 * dp).toInt()
        }
        opciones.forEach { (valor, texto) ->
            val chip = LayoutInflater.from(context).inflate(R.layout.item_chip, chips, false) as Chip
            chip.id = View.generateViewId()
            chip.text = texto
            chip.isChecked = valor == elegida
            chip.setOnClickListener { alElegir(valor) }
            chips.addView(chip)
        }
        grupos.addView(chips)
    }
}

package com.example.trackifyandroidstudio

import androidx.appcompat.widget.PopupMenu
import com.google.android.material.chip.Chip

/** Al tocar el chip (o su flecha) se abre un menú con las opciones y la elegida marcada. */
fun <T> Chip.alDesplegar(opciones: () -> List<Pair<T, String>>, elegida: () -> T, alElegir: (T) -> Unit) {
    setOnClickListener {
        isChecked = !isChecked // tocarlo lo marca solo: se deja como estaba hasta que se elija algo
        mostrarOpciones(opciones(), elegida(), alElegir)
    }
    setOnCloseIconClickListener { mostrarOpciones(opciones(), elegida(), alElegir) }
}

private fun <T> Chip.mostrarOpciones(opciones: List<Pair<T, String>>, elegida: T, alElegir: (T) -> Unit) {
    PopupMenu(context, this).apply {
        opciones.forEachIndexed { i, (_, texto) -> menu.add(0, i, i, texto) }
        menu.setGroupCheckable(0, true, true)
        val actual = opciones.indexOfFirst { it.first == elegida }
        if (actual >= 0) menu.getItem(actual).isChecked = true
        setOnMenuItemClickListener { alElegir(opciones[it.itemId].first); true }
        show()
    }
}

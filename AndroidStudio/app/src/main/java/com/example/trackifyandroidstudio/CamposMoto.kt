package com.example.trackifyandroidstudio

import android.content.Context
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Filter
import androidx.core.widget.doAfterTextChanged

/** Campos Marca y Modelo que se autocompletan: el modelo solo ofrece los de la marca escrita. */
class CamposMoto(private val etMarca: AutoCompleteTextView, private val etModelo: AutoCompleteTextView) {

    private val catalogo = catalogo(etMarca.context)
    private val sugerenciasModelo = Sugerencias(etModelo.context, emptyList())

    /** Lo escrito, con el nombre de la lista si está en ella. */
    val marca: String get() = CatalogoMotos.corregir(catalogo.marcas, etMarca.text.toString())
    val modelo: String get() = CatalogoMotos.corregir(catalogo.modelos(marca), etModelo.text.toString())

    init {
        etMarca.threshold = 1
        etModelo.threshold = 1
        etMarca.setAdapter(Sugerencias(etMarca.context, catalogo.marcas))
        etModelo.setAdapter(sugerenciasModelo)
        etMarca.doAfterTextChanged { sugerenciasModelo.opciones = catalogo.modelos(it.toString()) }
        etMarca.setOnItemClickListener { _, _, _, _ -> etModelo.requestFocus() }
        // Con la marca puesta, los modelos salen al entrar en el campo, sin escribir nada
        etModelo.setOnFocusChangeListener { _, conFoco -> if (conFoco) ofrecerModelos() }
        etModelo.setOnClickListener { ofrecerModelos() }
    }

    /** Rellena sin desplegar la lista. */
    fun poner(marca: String, modelo: String) {
        etMarca.setText(marca, false)
        etModelo.setText(modelo, false)
    }

    private fun ofrecerModelos() {
        if (etModelo.text.isNotEmpty() || sugerenciasModelo.opciones.isEmpty()) return
        sugerenciasModelo.mostrarTodas()
        etModelo.post { if (etModelo.isAttachedToWindow && etModelo.hasFocus()) etModelo.showDropDown() }
    }

    /** El filtro de Android solo mira el principio de cada palabra; este usa el del catálogo. */
    private class Sugerencias(context: Context, iniciales: List<String>) :
        ArrayAdapter<String>(context, R.layout.item_sugerencia, iniciales.toMutableList()) {

        @Volatile
        var opciones: List<String> = iniciales

        fun mostrarTodas() = mostrar(opciones)

        private fun mostrar(nuevas: List<String>) {
            setNotifyOnChange(false)
            clear()
            addAll(nuevas)
            notifyDataSetChanged()
        }

        private val filtro = object : Filter() {
            override fun performFiltering(escrito: CharSequence?): FilterResults {
                val encontradas = CatalogoMotos.buscar(opciones, escrito?.toString().orEmpty())
                // Si ya está escrita tal cual y no hay más, no hay nada que sugerir
                val utiles = if (encontradas.singleOrNull() == escrito?.toString()) emptyList() else encontradas
                return FilterResults().apply { values = utiles; count = utiles.size }
            }

            override fun publishResults(escrito: CharSequence?, resultado: FilterResults?) {
                @Suppress("UNCHECKED_CAST")
                mostrar(resultado?.values as? List<String> ?: emptyList())
            }
        }

        override fun getFilter(): Filter = filtro
    }

    private companion object {
        private var cargado: CatalogoMotos? = null

        fun catalogo(context: Context): CatalogoMotos = cargado
            ?: CatalogoMotos(context.assets.open("motos.txt").bufferedReader().use { it.readText() }).also { cargado = it }
    }
}

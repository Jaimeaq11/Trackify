package com.example.trackifyandroidstudio

import java.text.Normalizer

/** Marcas y modelos para autocompletar (`assets/motos.txt`). Lo que no esté se escribe a mano. */
class CatalogoMotos(texto: String) {

    private val modelosPorMarca: Map<String, List<String>> = texto.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .associate { linea ->
            linea.substringBefore(':').trim() to
                linea.substringAfter(':').split(',').map { it.trim() }.filter { it.isNotEmpty() }
        }

    val marcas: List<String> = modelosPorMarca.keys.toList()

    /** Vacía si la marca no está en la lista. */
    fun modelos(marca: String): List<String> =
        coincidencia(marcas, marca)?.let { modelosPorMarca[it] }.orEmpty()

    companion object {
        /** «mt07», «MT 07» y «MT-07» son lo mismo; «ténéré» y «tenere», también. */
        private fun clave(texto: String): String =
            Normalizer.normalize(texto.lowercase(), Normalizer.Form.NFD).filter { it.isLetterOrDigit() }

        /** Las que contienen lo escrito, primero las que empiezan por ello. */
        fun buscar(opciones: List<String>, escrito: String): List<String> {
            val buscado = clave(escrito)
            return opciones.filter { buscado in clave(it) }.sortedByDescending { clave(it).startsWith(buscado) }
        }

        private fun coincidencia(opciones: List<String>, escrito: String): String? =
            clave(escrito).takeIf { it.isNotEmpty() }?.let { buscada -> opciones.find { clave(it) == buscada } }

        /** Lo escrito con el nombre de la lista si es el mismo («yamaha» → «Yamaha»); si no, tal cual. */
        fun corregir(opciones: List<String>, escrito: String): String =
            coincidencia(opciones, escrito) ?: escrito.trim()
    }
}

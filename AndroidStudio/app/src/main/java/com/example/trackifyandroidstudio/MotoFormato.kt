package com.example.trackifyandroidstudio

import android.view.View
import android.widget.ImageView
import coil.load

/** Textos y foto de una moto, compartidos entre Perfil y su ficha. */
object MotoFormato {

    /** Una línea para la lista: marca y modelo si tiene apodo y, si no, "2019, 600 cc". */
    fun resumen(moto: MotoResponse): String =
        if (moto.apodo.isNullOrBlank()) listOfNotNull(moto.anio?.toString(), cilindrada(moto)).joinToString(", ")
        else marcaModelo(moto)

    /** Marca y modelo bajo el título de la ficha, o null si el título ya es eso (sin apodo). */
    fun subtitulo(moto: MotoResponse): String? = marcaModelo(moto).takeIf { !moto.apodo.isNullOrBlank() && it != moto.apodo }

    /** Para la ficha del detalle: (etiqueta, valor) de los datos que tiene la moto. */
    fun datos(moto: MotoResponse): List<Pair<String, String>> = listOf(
        "Año" to moto.anio?.toString(),
        "Cilindrada" to cilindrada(moto),
        "Potencia" to moto.potencia.takeIf { it > 0 }?.let { "${Formato.numero(it)} CV" },
        "Color" to moto.color
    ).mapNotNull { (etiqueta, valor) -> valor?.takeIf { it.isNotBlank() }?.let { etiqueta to it } }

    private fun marcaModelo(moto: MotoResponse) = "${moto.marca} ${moto.modelo}".trim()

    private fun cilindrada(moto: MotoResponse) = moto.cilindrada.takeIf { it > 0 }?.let { "$it cc" }

    fun cargarFoto(foto: ImageView, placeholder: ImageView, url: String?) {
        if (url.isNullOrBlank()) {
            foto.visibility = View.GONE
            placeholder.visibility = View.VISIBLE
            return
        }
        foto.visibility = View.VISIBLE
        placeholder.visibility = View.GONE
        foto.load(url) {
            crossfade(true)
            listener(onError = { _, _ ->
                foto.visibility = View.GONE
                placeholder.visibility = View.VISIBLE
            })
        }
    }
}

package com.example.trackifyandroidstudio

import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/**
 * Los puntos de una ruta, que son lo que más pesa de ella. No cambian una vez guardada, así que se quedan los de la última
 * que se ha abierto: el detalle y el mapa grande usan los mismos, sin volver a pedirlos. Todo en el hilo principal.
 */
object PuntosRuta {

    private var ultima: Pair<Long, List<PuntoResponse>>? = null
    /** Quién espera los puntos de cada ruta que se está pidiendo. */
    private val esperando = mutableMapOf<Long, MutableList<(List<PuntoResponse>?) -> Unit>>()

    /** [alLlegar] recibe null si no se han podido cargar. Si ya están guardados, los recibe al momento. */
    fun pedir(token: String, rutaId: Long, alLlegar: (List<PuntoResponse>?) -> Unit) =
        pedir(rutaId, alLlegar) { terminar ->
            RetrofitClient.api.obtenerPuntosRuta(token, rutaId).enqueue(object : Callback<List<PuntoResponse>> {
                override fun onResponse(call: Call<List<PuntoResponse>>, response: Response<List<PuntoResponse>>) =
                    terminar(response.body().takeIf { response.isSuccessful })

                override fun onFailure(call: Call<List<PuntoResponse>>, t: Throwable) = terminar(null)
            })
        }

    /** Si ya se están pidiendo los de esa ruta, espera a esa respuesta en vez de pedirlos dos veces. */
    fun pedir(
        rutaId: Long,
        alLlegar: (List<PuntoResponse>?) -> Unit,
        descargar: (terminar: (List<PuntoResponse>?) -> Unit) -> Unit
    ) {
        ultima?.takeIf { it.first == rutaId }?.let { return alLlegar(it.second) }
        esperando[rutaId]?.let {
            it += alLlegar
            return
        }
        esperando[rutaId] = mutableListOf(alLlegar)
        descargar { puntos ->
            if (puntos != null) ultima = rutaId to puntos
            esperando.remove(rutaId)?.forEach { it(puntos) }
        }
    }
}

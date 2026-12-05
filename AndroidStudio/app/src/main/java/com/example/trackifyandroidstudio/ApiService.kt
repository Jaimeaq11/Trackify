package com.example.trackifyandroidstudio

import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST

// 1. Clases con los mismos nombres que tu NuevaRutaDTO en IntelliJ
data class NuevaRutaRequest(
    val emailUsuario: String,
    val nombre: String,
    val descripcion: String,
    val fecha: String,
    val horaInicio: String,
    val horaFin: String,
    val distanciaKm: Double,
    val duracionSegundos: Long,
    val velocidadMaxima: Double,
    val inclinacionMaxima: Double,
    val puntos: List<PuntoRequest>
)

data class PuntoRequest(
    val latitud: Double,
    val longitud: Double,
    val velocidad: Double,
    val inclinacion: Double,
    val hora: String
)

// 2. Definición de la llamada POST /api/rutas
interface TrackifyApi {
    @POST("api/rutas")
    fun guardarRuta(@Body ruta: NuevaRutaRequest): Call<Long>
}

// 3. Cliente listo para apuntar a tu ordenador
object RetrofitClient {
    private const val BASE_URL = "http://192.168.1.45:8080/"

    val api: TrackifyApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(TrackifyApi::class.java)
    }
}
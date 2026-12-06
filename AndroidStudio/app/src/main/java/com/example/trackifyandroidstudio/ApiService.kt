package com.example.trackifyandroidstudio

import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.GET

data class LoginRequest(
    val email: String,
    val contrasenia: String
)

data class RegistroRequest(
    val nombre: String,
    val email: String,
    val contrasenia: String
)

data class AuthResponse(
    val token: String,
    val nombre: String,
    val email: String
)

// 1. Clases con los mismos nombres que tu NuevaRutaDTO en IntelliJ
data class NuevaRutaRequest(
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

data class RutaResponse(
    val id: Long,
    val nombre: String,
    val descripcion: String?,
    val fecha: String,
    val horaInicio: String?,
    val horaFin: String?,
    val distanciaKm: Double,
    val duracionSegundos: Long,
    val velocidadMaxima: Double,
    val inclinacionMaxima: Double
)

// 2. Definición de la llamada POST /api/rutas
interface TrackifyApi {

    @POST("api/auth/login")
    fun login(@Body request: LoginRequest): Call<AuthResponse>

    @POST("api/rutas")
    fun guardarRuta(
        @Header("Authorization") bearerToken: String,
        @Body ruta: NuevaRutaRequest
    ): Call<Long>

    @GET("api/rutas")
    fun obtenerMisRutas(
        @Header("Authorization") bearerToken: String
    ): Call<List<RutaResponse>>

    @POST("api/auth/registro")
    fun registrarMovil(@Body request: RegistroRequest): Call<AuthResponse>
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
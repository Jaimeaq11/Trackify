package com.example.trackifyandroidstudio

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.GET
import retrofit2.http.PUT
import retrofit2.http.Path
import java.io.Serializable
import java.util.concurrent.TimeUnit

data class LoginRequest(
    val email: String,
    val contrasenia: String
)

data class RegistroRequest(
    val nombre: String,
    val email: String,
    val contrasenia: String
)

data class GoogleLoginRequest(
    val idToken: String
)

data class AuthResponse(
    val token: String,
    val nombre: String?,
    val email: String,
    val pais: String? = null,
    val biografia: String? = null,
    val fotoURL: String? = null,
    val onboardingCompletado: Boolean? = null
)

data class PerfilUpdateRequest(
    val nombre: String,
    val pais: String,
    val biografia: String,
    val fotoURL: String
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
) : Serializable

/** Punto GPS de una ruta ya guardada (para pintar la trazada en el mapa). */
data class PuntoResponse(
    val latitud: Double,
    val longitud: Double,
    val velocidad: Double,
    val inclinacion: Double
)

data class ActualizarRutaRequest(
    val nombre: String,
    val descripcion: String
)

// 2. Definición de la llamada POST /api/rutas
interface TrackifyApi {

    @POST("api/auth/login")
    fun login(@Body request: LoginRequest): Call<AuthResponse>

    @POST("api/auth/google")
    fun loginGoogle(@Body request: GoogleLoginRequest): Call<AuthResponse>

    @POST("api/rutas")
    fun guardarRuta(
        @Header("Authorization") bearerToken: String,
        @Body ruta: NuevaRutaRequest
    ): Call<Long>

    @GET("api/rutas")
    fun obtenerMisRutas(
        @Header("Authorization") bearerToken: String
    ): Call<List<RutaResponse>>

    @GET("api/rutas/{id}/puntos")
    fun obtenerPuntosRuta(
        @Header("Authorization") bearerToken: String,
        @Path("id") id: Long
    ): Call<List<PuntoResponse>>

    @PUT("api/rutas/{id}")
    fun actualizarRuta(
        @Header("Authorization") bearerToken: String,
        @Path("id") id: Long,
        @Body request: ActualizarRutaRequest
    ): Call<RutaResponse>

    @DELETE("api/rutas/{id}")
    fun eliminarRuta(
        @Header("Authorization") bearerToken: String,
        @Path("id") id: Long
    ): Call<Void>

    @POST("api/auth/registro")
    fun registrarMovil(@Body request: RegistroRequest): Call<AuthResponse>

    @PUT("api/usuario/perfil")
    fun actualizarPerfil(
        @Header("Authorization") bearerToken: String,
        @Body perfil: PerfilUpdateRequest
    ): Call<Void>

    @DELETE("api/usuario")
    fun eliminarCuenta(
        @Header("Authorization") bearerToken: String
    ): Call<Void>
}

// 3. Cliente que apunta al backend desplegado en Render
object RetrofitClient {
    private const val BASE_URL = "https://trackify-sc4j.onrender.com/"

    /**
     * Si el servidor responde 401 a una petición con token (caducado o de una cuenta
     * que ya no existe), se cierra la sesión y se vuelve al login en vez de mostrar
     * errores de "revisa tu conexión" para siempre.
     * Excepción: al guardar una ruta no se echa al usuario, para no perder la ruta
     * que tiene en memoria (la pantalla ya ofrece reintentar).
     */
    private val interceptorSesion = Interceptor { chain ->
        val peticion = chain.request()
        val respuesta = chain.proceed(peticion)
        val esGuardarRuta = peticion.method == "POST" && peticion.url.encodedPath == "/api/rutas"
        if (respuesta.code == 401 && peticion.header("Authorization") != null && !esGuardarRuta) {
            TrackifyApp.sesionCaducada()
        }
        respuesta
    }

    val api: TrackifyApi by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(
                OkHttpClient.Builder()
                    .addInterceptor(interceptorSesion)
                    // Render (plan gratis) duerme el servidor y tarda hasta ~1 min en despertar
                    .connectTimeout(60, TimeUnit.SECONDS)
                    .readTimeout(60, TimeUnit.SECONDS)
                    .writeTimeout(60, TimeUnit.SECONDS)
                    .build()
            )
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(TrackifyApi::class.java)
    }
}
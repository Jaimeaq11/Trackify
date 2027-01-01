package com.example.trackifyandroidstudio

import okhttp3.Interceptor
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import retrofit2.Call
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.Part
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

/** El registro con correo no da token: la cuenta se activa al pulsar el enlace del correo. */
data class RegistroResponse(
    val email: String,
    val verificacionPendiente: Boolean = true
)

/** Token del enlace del correo, cuando la app lo abre (App Links). */
data class VerificarCorreoRequest(
    val token: String
)

data class ReenviarVerificacionRequest(
    val email: String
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

/** Lo que se edita del perfil. El servidor manda y recibe siempre los cuatro datos, nunca null. */
data class DatosPerfil(
    val nombre: String,
    val pais: String,
    val biografia: String,
    val fotoURL: String
) {
    fun recortado() = DatosPerfil(nombre.trim(), pais.trim(), biografia.trim(), fotoURL)

    /**
     * Lo escrito en el móvil, con lo del servidor en lo que no se ha tocado desde [antes]. Sin esto, cambiar
     * solo el nombre en el móvil pisaba la descripción que se hubiera puesto en la web.
     */
    fun conLoDelServidor(antes: DatosPerfil, servidor: DatosPerfil) = DatosPerfil(
        if (nombre == antes.nombre) servidor.nombre else nombre,
        if (pais == antes.pais) servidor.pais else pais,
        if (biografia == antes.biografia) servidor.biografia else biografia,
        if (fotoURL == antes.fotoURL) servidor.fotoURL else fotoURL
    )
}

// 1. Clases con los mismos nombres que tu NuevaRutaDTO en IntelliJ
data class NuevaRutaRequest(
    val nombre: String,
    val descripcion: String,
    val fecha: String,
    val horaInicio: String,
    val horaFin: String,
    val distanciaKm: Double,
    /** Tiempo en marcha, sin las paradas. */
    val duracionSegundos: Long,
    val duracionTotalSegundos: Long,
    val velocidadMaxima: Double,
    val inclinacionMaxima: Double,
    /** Mayor tumbada a cada lado, en positivo. */
    val inclinacionMaxIzquierda: Double,
    val inclinacionMaxDerecha: Double,
    /** Origen.name: "DISPOSITIVO" o "MOVIL". */
    val origen: String,
    val puntos: List<PuntoRequest>,
    /** Serie del dispositivo con el que se grabó: el servidor asocia la ruta a su moto. */
    val dispositivoSerie: String? = null,
    val motoId: Long? = null,
    /** La misma en cada reintento: el servidor reconoce la ruta y no la guarda dos veces. */
    val claveSubida: String? = null
)


data class PuntoRequest(
    val latitud: Double,
    val longitud: Double,
    val velocidad: Double,
    val inclinacion: Double,
    val hora: String,
    /** Hacia dónde: IZQUIERDA o DERECHA; null si iba recto. */
    val lado: String? = null,
    /** Calidad del GPS del dispositivo: se guarda para revisar las rutas, no sale en la app. */
    val satelites: Int? = null,
    val hdop: Double? = null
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
    val inclinacionMaxima: Double,
    val motoId: Long? = null,
    val motoNombre: String? = null,
    val origen: String = Origen.DISPOSITIVO.name,
    val inclinacionMaxIzquierda: Double = 0.0,
    val inclinacionMaxDerecha: Double = 0.0,
    /** Con las paradas incluidas; null en las rutas de antes de detectarlas. */
    val duracionTotalSegundos: Long? = null,
    val fotos: List<FotoRutaResponse>? = null,
    /** El recorrido reducido, para dibujarlo en la lista (ver leerTrazada). */
    val trazada: String? = null,
    /** Si los demás la ven en la comunidad; null si el servidor no lo dice (uno antiguo, o recién guardada). */
    val publicada: Boolean? = null,
    /** El que la grabó, solo recién guardada: la moto la pone el servidor y aún no se sabe (ver conSuMoto). */
    val dispositivoSerie: String? = null,
    /** La de su ficha en AlmacenRutas, si le queda algo pendiente; null si el servidor no la manda o se subió sin ella. */
    val claveSubida: String? = null
) : Serializable

/** Recién guardada con el dispositivo, su moto es la que lo lleva. Sin esto, al editarla parecería que no tiene y se le quitaría. */
fun RutaResponse.conSuMoto(motos: List<MotoResponse>): RutaResponse {
    if (motoId != null || dispositivoSerie == null) return this
    val moto = motos.firstOrNull { it.dispositivoSerie.equals(dispositivoSerie, ignoreCase = true) } ?: return this
    return copy(motoId = moto.id, motoNombre = moto.nombre)
}

/** Si lleva candado. Fuera de la comunidad lo llevarían todas, así que ninguna. */
fun RutaResponse.soloLaVesTu(enComunidad: Boolean): Boolean = enComunidad && publicada == false

/** Punto GPS de una ruta ya guardada (para pintar la trazada en el mapa). */
data class PuntoResponse(
    val latitud: Double,
    val longitud: Double,
    val velocidad: Double,
    val inclinacion: Double,
    /** IZQUIERDA o DERECHA; null si iba recto o en las rutas de antes de guardarlo. */
    val lado: String? = null,
    /** "10:15:30". Solo hace falta para exportar la ruta. */
    val hora: String? = null
)

data class ActualizarRutaRequest(
    val nombre: String,
    val descripcion: String,
    /** null = no cambiar la moto, 0 = quitarla, otro = poner esa moto. */
    val motoId: Long? = null
)

data class FotoRutaResponse(
    val id: Long,
    val url: String,
    /** Copia pequeña para los listados (la original si no hay). */
    val miniatura: String? = null
) : Serializable

data class FotoSubidaResponse(
    val fotoURL: String
)

/** Moto del usuario. "nombre" lo calcula el servidor (apodo o marca + modelo). */
data class MotoResponse(
    val id: Long,
    val marca: String,
    val modelo: String,
    val apodo: String? = null,
    val anio: Int? = null,
    val cilindrada: Int = 0,
    val color: String? = null,
    val potencia: Double = 0.0,
    val fotoURL: String? = null,
    val nombre: String = "",
    val dispositivoSerie: String? = null
) : Serializable

data class MotoRequest(
    val marca: String,
    val modelo: String,
    val apodo: String?,
    val anio: Int?,
    val cilindrada: Int?,
    val color: String?,
    val potencia: Double?
)

data class EstadisticasMoto(
    val rutas: Long = 0,
    val distanciaKm: Double = 0.0,
    val segundos: Long = 0,
    val inclinacionMaxima: Double = 0.0,
    val inclinacionMaxIzquierda: Double = 0.0,
    val inclinacionMaxDerecha: Double = 0.0,
    val velocidadMaxima: Double = 0.0
)

data class MotoDetalleResponse(
    val moto: MotoResponse,
    val estadisticas: EstadisticasMoto
)

/** Dispositivo Trackify vinculado a la cuenta (uno por moto). */
data class DispositivoResponse(
    val id: Long,
    val serie: String,
    val nombreBle: String,
    val motoId: Long? = null,
    val motoNombre: String? = null
)

data class VincularRequest(
    val serie: String,
    val pin: String,
    val motoId: Long
)

// 2. Definición de la llamada POST /api/rutas
interface TrackifyApi {

    /** Despierta el servidor (Render) y la BD; no necesita token. */
    @GET("api/ping")
    fun ping(): Call<Void>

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
    fun registrarMovil(@Body request: RegistroRequest): Call<RegistroResponse>

    /** Verifica la cuenta con el token del enlace y devuelve la sesión (como el login). */
    @POST("api/auth/verificar")
    fun verificarCorreo(@Body request: VerificarCorreoRequest): Call<AuthResponse>

    /** Responde siempre 200, exista o no la cuenta (no revela qué correos están registrados). */
    @POST("api/auth/reenviar-verificacion")
    fun reenviarVerificacion(@Body request: ReenviarVerificacionRequest): Call<Void>

    /** El perfil como está ahora: se puede haber cambiado en la web. */
    @GET("api/usuario/perfil")
    fun obtenerPerfil(@Header("Authorization") bearerToken: String): Call<DatosPerfil>

    @PUT("api/usuario/perfil")
    fun actualizarPerfil(
        @Header("Authorization") bearerToken: String,
        @Body perfil: DatosPerfil
    ): Call<Void>

    @DELETE("api/usuario")
    fun eliminarCuenta(
        @Header("Authorization") bearerToken: String
    ): Call<Void>

    @Multipart
    @POST("api/usuario/foto")
    fun subirFotoPerfil(
        @Header("Authorization") bearerToken: String,
        @Part foto: MultipartBody.Part
    ): Call<FotoSubidaResponse>

    // ---------- Fotos de rutas ----------

    @GET("api/rutas/{id}/fotos")
    fun obtenerFotosRuta(
        @Header("Authorization") bearerToken: String,
        @Path("id") id: Long
    ): Call<List<FotoRutaResponse>>

    @Multipart
    @POST("api/rutas/{id}/fotos")
    fun subirFotoRuta(
        @Header("Authorization") bearerToken: String,
        @Path("id") id: Long,
        @Part foto: MultipartBody.Part
    ): Call<FotoRutaResponse>

    @DELETE("api/rutas/{id}/fotos/{fotoId}")
    fun eliminarFotoRuta(
        @Header("Authorization") bearerToken: String,
        @Path("id") id: Long,
        @Path("fotoId") fotoId: Long
    ): Call<Void>

    // ---------- Motos ----------

    @GET("api/motos")
    fun obtenerMotos(@Header("Authorization") bearerToken: String): Call<List<MotoResponse>>

    @GET("api/motos/{id}")
    fun obtenerMoto(
        @Header("Authorization") bearerToken: String,
        @Path("id") id: Long
    ): Call<MotoDetalleResponse>

    @POST("api/motos")
    fun crearMoto(
        @Header("Authorization") bearerToken: String,
        @Body moto: MotoRequest
    ): Call<MotoResponse>

    @PUT("api/motos/{id}")
    fun editarMoto(
        @Header("Authorization") bearerToken: String,
        @Path("id") id: Long,
        @Body moto: MotoRequest
    ): Call<MotoResponse>

    @DELETE("api/motos/{id}")
    fun eliminarMoto(
        @Header("Authorization") bearerToken: String,
        @Path("id") id: Long
    ): Call<Void>

    @Multipart
    @POST("api/motos/{id}/foto")
    fun subirFotoMoto(
        @Header("Authorization") bearerToken: String,
        @Path("id") id: Long,
        @Part foto: MultipartBody.Part
    ): Call<MotoResponse>

    // ---------- Dispositivos ----------

    @GET("api/dispositivos")
    fun obtenerDispositivos(@Header("Authorization") bearerToken: String): Call<List<DispositivoResponse>>

    @POST("api/dispositivos/vincular")
    fun vincularDispositivo(
        @Header("Authorization") bearerToken: String,
        @Body request: VincularRequest
    ): Call<DispositivoResponse>

    @POST("api/dispositivos/{serie}/desvincular")
    fun desvincularDispositivo(
        @Header("Authorization") bearerToken: String,
        @Path("serie") serie: String
    ): Call<Void>
}

/** Mensaje de error que manda el servidor en texto (o null si es HTML/JSON o vacío). */
fun <T> Response<T>.mensajeError(): String? {
    val texto = try { errorBody()?.string()?.trim() } catch (_: Exception) { null }
    if (texto.isNullOrBlank() || texto.startsWith("<") || texto.startsWith("{")) return null
    return texto.take(200)
}

// 3. Cliente del backend: Render en release y el servidor local en debug (build.gradle.kts)
object RetrofitClient {
    const val BASE_URL = BuildConfig.URL_SERVIDOR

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

    private val cliente = OkHttpClient.Builder()
        .addInterceptor(interceptorSesion)
        // Render (plan gratis) duerme el servidor y tarda hasta ~1 min en despertar
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun retrofit(cliente: OkHttpClient) = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(cliente)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val api: TrackifyApi by lazy { retrofit(cliente).create(TrackifyApi::class.java) }

    /** Todas sus llamadas llevan el token: se pone aquí, antes del interceptor que mira si ha caducado. */
    val comunidad: ComunidadApi by lazy {
        val conToken = cliente.newBuilder().apply {
            interceptors().add(0, Interceptor { chain ->
                val token = TrackifyApp.token().orEmpty()
                chain.proceed(chain.request().newBuilder().header("Authorization", "Bearer $token").build())
            })
        }.build()
        retrofit(conToken).create(ComunidadApi::class.java)
    }
}
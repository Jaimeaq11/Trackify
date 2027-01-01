package com.example.trackifyandroidstudio

import android.app.Activity
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import java.io.Serializable

// Los mismos nombres que Respuestas.java en el servidor. De otros no llega nunca ni la velocidad ni el tiempo ni las horas.

enum class Relacion { YO, NINGUNA, SOLICITADO, SIGUIENDO }

/** Cómo está uno mismo en la comunidad. */
data class Estado(
    val dentro: Boolean,
    val nombreUsuario: String?,
    val publica: Boolean,
    val suspendido: Boolean,
    val normasPendientes: Boolean,
    val solicitudes: Int,
    /** Con qué salen elegidas las rutas nuevas; null si nunca lo ha elegido. */
    val visibilidadNuevas: Visibilidad? = null
)

data class Sitio(
    val id: Long,
    val nombre: String,
    val latitud: Double,
    val longitud: Double,
    val distanciaM: Int
) : Serializable

data class Motero(
    val nombreUsuario: String,
    val nombre: String?,
    val fotoURL: String?,
    val relacion: Relacion
)

data class Perfil(
    val nombreUsuario: String,
    val nombre: String?,
    val fotoURL: String?,
    val pais: String?,
    val biografia: String?,
    val rutas: Long,
    val seguidores: Long,
    val seguidos: Long,
    val publica: Boolean,
    val relacion: Relacion,
    val puedeVer: Boolean
)

data class FotoPublica(val url: String, val miniatura: String?)

data class PublicacionVista(
    val id: Long,
    val autor: Motero,
    val nombre: String,
    val descripcion: String?,
    val fecha: String,
    val km: Long,
    val moto: String?,
    /** null si no se enseña o no se midió. */
    val inclinacionIzquierda: Double?,
    val inclinacionDerecha: Double?,
    /** Ver tramosPublicos. */
    val trazada: String?,
    val fotos: List<FotoPublica>,
    val meGusta: Long,
    val meGustaAMi: Boolean
)

/** [siguiente] es lo que hay que mandar en antesDe para seguir; null si no hay más. */
data class Pagina(val publicaciones: List<PublicacionVista>, val siguiente: Long?)

/** [ensenarInclinacion] es null si no está publicada. */
data class Publicada(val publicada: Boolean, val ensenarInclinacion: Boolean? = null)

data class Entrada(val nombreUsuario: String, val mayorDe16: Boolean, val normas: Int, val publica: Boolean)
/** Solo un aviso: al guardarlo, el servidor puede decir que ya está cogido. */
data class NombreLibre(val libre: Boolean)
data class NombreUsuario(val nombreUsuario: String)
data class Privacidad(val publica: Boolean)
data class Normas(val normas: Int)
data class DatosSitio(val nombre: String, val latitud: Double, val longitud: Double, val distanciaM: Int)
data class Publicar(val ensenarInclinacion: Boolean)

enum class MotivoDenuncia(val texto: String) {
    CONDUCCION_PELIGROSA("Conducción peligrosa"), CONTENIDO_OFENSIVO("Contenido ofensivo"), ACOSO("Acoso"),
    DATOS_PERSONALES("Datos personales"), SPAM("Spam"), OTRO("Otro motivo")
}

/** Lo que dice el servidor (Acceso.noExiste) de algo que no existe o que no se puede ver: no dice cuál de las dos. */
const val NO_DISPONIBLE = "No existe o ya no está disponible"

/** De una publicación o de una persona, no de las dos. */
data class NuevaDenuncia(
    val motivo: MotivoDenuncia,
    val comentario: String?,
    val publicacionId: Long? = null,
    val nombreUsuario: String? = null
)

/** Las llamadas de la comunidad. El token lo pone RetrofitClient. */
interface ComunidadApi {

    // ---------- Yo en la comunidad ----------

    @GET("api/comunidad")
    fun estado(): Call<Estado>

    @POST("api/comunidad/entrar")
    fun entrar(@Body entrada: Entrada): Call<Estado>

    @DELETE("api/comunidad/salir")
    fun salir(): Call<Void>

    @GET("api/comunidad/nombre-libre")
    fun nombreLibre(@Query("nombre") nombre: String): Call<NombreLibre>

    @PUT("api/comunidad/nombre-usuario")
    fun cambiarNombre(@Body nombre: NombreUsuario): Call<Estado>

    @PUT("api/comunidad/privacidad")
    fun cambiarPrivacidad(@Body privacidad: Privacidad): Call<Estado>

    /** Con qué salen elegidas las rutas nuevas, en cualquier móvil. */
    @PUT("api/comunidad/visibilidad")
    fun cambiarVisibilidad(@Body visibilidad: Visibilidad): Call<Estado>

    @PUT("api/comunidad/normas")
    fun aceptarNormas(@Body normas: Normas): Call<Estado>

    // ---------- Sitios ocultos ----------

    @GET("api/comunidad/sitios-ocultos")
    fun sitios(): Call<List<Sitio>>

    @POST("api/comunidad/sitios-ocultos")
    fun crearSitio(@Body sitio: DatosSitio): Call<Sitio>

    @PUT("api/comunidad/sitios-ocultos/{id}")
    fun editarSitio(@Path("id") id: Long, @Body sitio: DatosSitio): Call<Sitio>

    @DELETE("api/comunidad/sitios-ocultos/{id}")
    fun borrarSitio(@Path("id") id: Long): Call<Void>

    // ---------- Publicaciones ----------

    @GET("api/comunidad/rutas/{id}/publicacion")
    fun estaPublicada(@Path("id") rutaId: Long): Call<Publicada>

    @PUT("api/comunidad/rutas/{id}/publicacion")
    fun publicar(@Path("id") rutaId: Long, @Body publicar: Publicar): Call<PublicacionVista>

    @DELETE("api/comunidad/rutas/{id}/publicacion")
    fun dejarDePublicar(@Path("id") rutaId: Long): Call<Void>

    @GET("api/comunidad/feed")
    fun feed(@Query("antesDe") antesDe: Long?): Call<Pagina>

    @GET("api/comunidad/publicaciones/{id}")
    fun publicacion(@Path("id") id: Long): Call<PublicacionVista>

    @GET("api/comunidad/publicaciones/{id}/me-gusta")
    fun quienesDieronMeGusta(@Path("id") id: Long): Call<List<Motero>>

    @PUT("api/comunidad/publicaciones/{id}/me-gusta")
    fun meGusta(@Path("id") id: Long): Call<Void>

    @DELETE("api/comunidad/publicaciones/{id}/me-gusta")
    fun quitarMeGusta(@Path("id") id: Long): Call<Void>

    // ---------- Gente ----------

    @GET("api/comunidad/usuarios")
    fun buscar(@Query("buscar") texto: String): Call<List<Motero>>

    @GET("api/comunidad/usuarios/{nombre}")
    fun perfil(@Path("nombre") nombreUsuario: String): Call<Perfil>

    @GET("api/comunidad/usuarios/{nombre}/publicaciones")
    fun publicacionesDe(@Path("nombre") nombreUsuario: String, @Query("antesDe") antesDe: Long?): Call<Pagina>

    @GET("api/comunidad/usuarios/{nombre}/seguidores")
    fun seguidores(@Path("nombre") nombreUsuario: String): Call<List<Motero>>

    @GET("api/comunidad/usuarios/{nombre}/seguidos")
    fun seguidos(@Path("nombre") nombreUsuario: String): Call<List<Motero>>

    @PUT("api/comunidad/usuarios/{nombre}/seguir")
    fun seguir(@Path("nombre") nombreUsuario: String): Call<Perfil>

    @DELETE("api/comunidad/usuarios/{nombre}/seguir")
    fun dejarDeSeguir(@Path("nombre") nombreUsuario: String): Call<Perfil>

    @DELETE("api/comunidad/seguidores/{nombre}")
    fun quitarSeguidor(@Path("nombre") nombreUsuario: String): Call<Void>

    @GET("api/comunidad/solicitudes")
    fun solicitudes(): Call<List<Motero>>

    @PUT("api/comunidad/solicitudes/{nombre}")
    fun aceptar(@Path("nombre") nombreUsuario: String): Call<Void>

    @DELETE("api/comunidad/solicitudes/{nombre}")
    fun rechazar(@Path("nombre") nombreUsuario: String): Call<Void>

    @GET("api/comunidad/bloqueados")
    fun bloqueados(): Call<List<Motero>>

    @PUT("api/comunidad/usuarios/{nombre}/bloquear")
    fun bloquear(@Path("nombre") nombreUsuario: String): Call<Void>

    @DELETE("api/comunidad/usuarios/{nombre}/bloquear")
    fun desbloquear(@Path("nombre") nombreUsuario: String): Call<Void>

    @POST("api/comunidad/denuncias")
    fun denunciar(@Body denuncia: NuevaDenuncia): Call<Void>
}

/**
 * Hace la llamada y contesta solo si la pantalla sigue abierta. [alFallar] recibe el motivo para enseñarlo: lo que diga el
 * servidor o, si no contesta, que se revise la conexión. En las llamadas sin respuesta (Void), [alTerminar] recibe null.
 */
fun <T> Call<T>.responder(pantalla: Activity, alFallar: (String) -> Unit, alTerminar: (T?) -> Unit) =
    enqueue(object : Callback<T> {
        private fun cerrada() = pantalla.isFinishing || pantalla.isDestroyed

        override fun onResponse(call: Call<T>, response: Response<T>) {
            if (cerrada()) return
            if (response.isSuccessful) alTerminar(response.body())
            else alFallar(response.mensajeError() ?: "Algo ha fallado. Inténtalo de nuevo.")
        }

        override fun onFailure(call: Call<T>, t: Throwable) {
            if (!cerrada()) alFallar("No se pudo conectar. Revisa tu conexión.")
        }
    })

package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.Context
import androidx.lifecycle.MutableLiveData
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/** Cómo está el usuario en la comunidad, para saber qué enseñarle. Quien decide de verdad es siempre el servidor. */
object Comunidad {

    /** Las normas que se aceptan al entrar. La misma que MiembroService.VERSION_NORMAS. */
    const val VERSION_NORMAS = 2

    /** Sin avisar de nada si falla: se queda con lo último que se supo. */
    fun sincronizar(pantalla: Activity, alCambiar: () -> Unit = {}) =
        RetrofitClient.comunidad.estado().responder(pantalla, alFallar = {}) {
            if (it != null) {
                guardar(pantalla, it)
                alCambiar()
            }
        }

    fun guardar(pantalla: Activity, estado: Estado) {
        SessionManager(pantalla).guardarEnComunidad(estado.activo, estado.nombreUsuario, estado.publica)
        if (!estado.dentro) RutasPendientes.noPublicarNinguna(pantalla) // pudo salir desde otro móvil
        solicitudes.value = if (estado.activo) estado.solicitudes else 0
        igualarVisibilidad(pantalla.applicationContext, estado.visibilidadNuevas)
    }

    // ---------- Con qué visibilidad salen las rutas nuevas: va con la cuenta, no con el móvil ----------

    private fun igualarVisibilidad(app: Context, servidor: Visibilidad?) {
        if (mandaLaDelMovil(servidor, Ajustes.visibilidadElegida(app), Ajustes.visibilidadSinSubir(app))) subirVisibilidad(app)
        else if (servidor != null) Ajustes.guardarVisibilidadNuevas(app, servidor, sinSubir = false)
    }

    fun elegirVisibilidadNuevas(app: Context, visibilidad: Visibilidad) {
        Ajustes.guardarVisibilidadNuevas(app, visibilidad, sinSubir = true)
        subirVisibilidad(app)
    }

    /** Sin avisar si falla: en este móvil ya vale, y se vuelve a intentar al abrir la app. */
    private fun subirVisibilidad(app: Context) {
        val email = SessionManager(app).obtenerEmail()
        val enviada = Ajustes.visibilidadElegida(app, email) ?: return
        RetrofitClient.comunidad.cambiarVisibilidad(enviada).enqueue(object : Callback<Estado> {
            override fun onResponse(call: Call<Estado>, response: Response<Estado>) {
                // Si mientras tanto se ha elegido otra, esa sigue sin subir
                if (response.isSuccessful && Ajustes.visibilidadElegida(app, email) == enviada) {
                    Ajustes.guardarVisibilidadNuevas(app, enviada, sinSubir = false, email = email)
                }
            }

            override fun onFailure(call: Call<Estado>, t: Throwable) = Unit
        })
    }

    /** Cuántos esperan a que les aceptes: el punto de la pestaña. */
    val solicitudes = MutableLiveData(0)

    // ---------- Lo que se cambia en una pantalla y también se ve en las de debajo ----------

    /** Hay que volver a pedir el feed: se ha seguido o bloqueado a alguien, o publicado una ruta. */
    @Volatile var feedViejo = false

    private val cambiadas = HashMap<Long, PublicacionVista>()
    private val quitadas = HashSet<Long>()
    private val enviando = HashSet<Long>()

    /** Lo que ya se ve, con los "me gusta" de otras pantallas y sin lo denunciado. */
    fun alDia(lista: List<PublicacionVista>) = lista.filter { it.id !in quitadas }.map { cambiadas[it.id] ?: it }

    /** Recién llegadas del servidor: valen más que lo apuntado aquí. */
    fun recibir(lista: List<PublicacionVista>) = lista.forEach { p ->
        if (p.id in cambiadas && p.id !in enviando) cambiadas[p.id] = p
    }

    /** Al cerrar sesión: lo de esta cuenta no vale para la siguiente. */
    fun olvidar() {
        solicitudes.postValue(0)
        feedViejo = false
        cambiadas.clear()
        quitadas.clear()
    }

    /** Denunciada: a quien denuncia le desaparece. */
    fun quitar(publicacionId: Long) {
        quitadas += publicacionId
        feedViejo = true
    }

    /**
     * Cambia al tocar, sin esperar al servidor; si falla, vuelve atrás. Los toques de más mientras se envía no cuentan.
     * No usa responder(): aunque se cierre la pantalla, hay que saber cómo ha quedado.
     */
    fun tocarMeGusta(publicacion: PublicacionVista, alFallar: (String) -> Unit, alCambiar: (PublicacionVista) -> Unit) {
        val id = publicacion.id
        if (!enviando.add(id)) return
        val nueva = publicacion.conMeGustaCambiado()
        fun dejar(p: PublicacionVista) {
            cambiadas[id] = p
            alCambiar(p)
        }
        dejar(nueva)
        val llamada = if (nueva.meGustaAMi) RetrofitClient.comunidad.meGusta(id) else RetrofitClient.comunidad.quitarMeGusta(id)
        llamada.enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                enviando -= id
                if (!response.isSuccessful) volver(response.mensajeError() ?: "Algo ha fallado. Inténtalo de nuevo.")
            }

            override fun onFailure(call: Call<Void>, t: Throwable) {
                enviando -= id
                volver("No se pudo conectar. Revisa tu conexión.")
            }

            private fun volver(motivo: String) {
                dejar(publicacion)
                alFallar(motivo)
            }
        })
    }
}

fun PublicacionVista.conMeGustaCambiado() =
    copy(meGustaAMi = !meGustaAMi, meGusta = (meGusta + if (meGustaAMi) -1 else 1).coerceAtLeast(0))

/** Si ha cambiado algo más (su dueño la ha editado), hay que volver a pintar la tarjeta entera. */
fun soloCambiaElMeGusta(antes: PublicacionVista, ahora: PublicacionVista) =
    antes.copy(meGusta = ahora.meGusta, meGustaAMi = ahora.meGustaAMi) == ahora

/** Al seguir a alguien, sin esperar al servidor: a una cuenta privada solo se le pide. */
fun Perfil.alSeguir() =
    if (publica) copy(relacion = Relacion.SIGUIENDO, seguidores = seguidores + 1) else copy(relacion = Relacion.SOLICITADO)

/** Dejar de seguir o cancelar la solicitud, que aún no contaba como seguidor. */
fun Perfil.alDejarDeSeguir() = copy(
    relacion = Relacion.NINGUNA,
    seguidores = if (relacion == Relacion.SIGUIENDO) (seguidores - 1).coerceAtLeast(0) else seguidores
)

/** Si se ha publicado algo mientras tanto, la página siguiente puede repetir alguna. */
fun juntar(ya: List<PublicacionVista>, nuevas: List<PublicacionVista>) = (ya + nuevas).distinctBy { it.id }

/** "Lunes · Honda CBR600RR". Solo el día: la hora diría cuándo no estás en casa. */
fun PublicacionVista.diaYMoto() = listOfNotNull(Formato.fechaCercana(fecha, null), moto?.takeIf { it.isNotBlank() }).joinToString(" · ")

/** "← 35,2°   38,1° →", o null si no se enseña. */
fun PublicacionVista.inclinaciones(): String? = listOfNotNull(
    inclinacionIzquierda?.let { "← ${Formato.inclinacion(it)}" },
    inclinacionDerecha?.let { "${Formato.inclinacion(it)} →" }
).takeIf { it.isNotEmpty() }?.joinToString("   ")

/** Puede usar la comunidad: está dentro, no está suspendido y tiene las normas aceptadas. */
val Estado.activo get() = dentro && !suspendido && !normasPendientes

enum class Correccion { PRIVACIDAD, NOMBRE }

/**
 * Lo que hay que cambiar si ya había entrado con otros datos: se perdió la respuesta, y al repetirlo el servidor no los cambia.
 * Sin [nombre] se deja el que tiene.
 */
fun Estado.correcciones(nombre: String?, publica: Boolean): List<Correccion> = listOfNotNull(
    Correccion.PRIVACIDAD.takeIf { this.publica != publica },
    Correccion.NOMBRE.takeIf { nombre != null && nombre != nombreUsuario }
)

/** Bajo el interruptor de cuenta pública, al entrar y en Ajustes. */
fun textoPrivacidad(publica: Boolean) =
    if (publica) "Cualquiera de la comunidad ve lo que publicas" else "Solo quien tú aceptes verá lo que publicas"

private val NOMBRE_USUARIO = Regex("[a-z0-9._]{3,20}")

/** Por qué no vale ese @usuario, o null si vale. Que no esté cogido solo lo sabe el servidor. */
fun errorNombreUsuario(nombre: String): String? = when {
    nombre.length < 3 -> "Al menos 3 caracteres"
    nombre.length > 20 -> "Como mucho 20 caracteres"
    !NOMBRE_USUARIO.matches(nombre) -> "Solo letras sin tilde, números, puntos y guiones bajos"
    else -> null
}

/** El servidor contesta con un texto: los de este campo se enseñan debajo de él. */
fun esDelNombreUsuario(motivo: String) = motivo.contains("nombre de usuario", ignoreCase = true)

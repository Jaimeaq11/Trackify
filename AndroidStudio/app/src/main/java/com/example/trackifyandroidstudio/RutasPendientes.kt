package com.example.trackifyandroidstudio

import android.content.Context
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.LiveData
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import retrofit2.Call
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Rutas que no se pudieron subir al guardarlas. Se quedan en el móvil y Android las sube en cuanto hay internet,
 * también con la app cerrada (WorkManager).
 */
object RutasPendientes {

    private const val TRABAJO = "subir_rutas"
    private val principal = Handler(Looper.getMainLooper())

    fun almacen(context: Context) = AlmacenRutas(File(context.applicationContext.filesDir, "rutas_pendientes"))

    /** Las de la cuenta que ha entrado, para enseñarlas. */
    fun lista(context: Context): List<RutaPendiente> = almacen(context).visibles(SessionManager(context).obtenerEmail())

    /** Guarda la ruta en el móvil con sus fotos. [alTerminar]: cuántas fotos no se pudieron leer, o null si no se pudo guardar. */
    fun guardar(
        context: Context,
        ruta: NuevaRutaRequest,
        fotos: List<Uri>,
        visibilidad: Visibilidad? = null,
        email: String = SessionManager(context).obtenerEmail(),
        alTerminar: (Int?) -> Unit
    ) {
        val app = context.applicationContext
        thread {
            val almacen = almacen(app)
            val clave = ruta.claveSubida.orEmpty()
            val ilegibles = try {
                val fallidas = dejarFotos(app, almacen, clave, fotos)
                almacen.guardar(ruta, email, visibilidad)
                fallidas
            } catch (_: IOException) {
                almacen.borrar(clave)
                null
            }
            principal.post {
                if (ilegibles != null) subir(app)
                alTerminar(ilegibles)
            }
        }
    }

    /** Comprimidas, listas para subir. Devuelve cuántas no se pudieron leer. */
    private fun dejarFotos(app: Context, almacen: AlmacenRutas, clave: String, fotos: List<Uri>): Int {
        almacen.borrarFotos(clave) // las de un intento que se quedó a medias pueden no ser las de ahora
        return fotos.withIndex().count { (i, uri) ->
            val bytes = runCatching { SubidaFotos.comprimir(app, uri) }.getOrNull()
            if (bytes != null) almacen.guardarFoto(clave, i, bytes)
            bytes == null
        }
    }

    // ---------- La ruta ya está en el servidor y el resto lo hace la pantalla de guardar ----------

    /**
     * Apunta lo que falta y lo aparta de la cola. Si Android mata la app a mitad, al volver a abrirla la cola lo termina;
     * si no, hay que acabar llamando a [acabar] o a [dejarSeguir].
     */
    fun apuntar(context: Context, ruta: NuevaRutaRequest, email: String, id: Long, visibilidad: Visibilidad) {
        val almacen = almacen(context)
        almacen.apartar(ruta.claveSubida.orEmpty())
        try {
            almacen.apuntar(ruta, email, id, visibilidad)
        } catch (_: IOException) {
            // Sin espacio no queda red de seguridad, pero la pantalla sigue pudiendo terminarla
        }
    }

    /** Deja las fotos en el móvil hasta que se suban. [alTerminar]: cuántas no se pudieron leer. */
    fun prepararFotos(context: Context, clave: String, fotos: List<Uri>, alTerminar: (Int) -> Unit) {
        val app = context.applicationContext
        thread {
            val almacen = almacen(app)
            val ilegibles = try {
                dejarFotos(app, almacen, clave, fotos)
            } catch (_: IOException) {
                fotos.size - almacen.fotos(clave).size
            }
            principal.post { alTerminar(ilegibles) }
        }
    }

    /** No le falta nada, salvo que la ficha haya cambiado desde [hecha]. */
    fun acabar(context: Context, clave: String, hecha: RutaPendiente?) {
        if (hecha != null) almacen(context).terminar(hecha)
        dejarSeguir(context, clave)
    }

    /** Lo que le quede, que lo haga la cola. */
    fun dejarSeguir(context: Context, clave: String) {
        almacen(context).soltar(clave)
        subirSiHay(context)
    }

    /** Ha salido de la comunidad, aquí o en otro móvil. */
    fun noPublicarNinguna(context: Context) {
        try {
            almacen(context).noPublicarNinguna(SessionManager(context).obtenerEmail())
        } catch (_: IOException) {
            // Sin espacio no se puede apuntar. Mientras esté fuera, el servidor tampoco las publica
        }
    }

    /** Las sube ya, o cuando haya internet. */
    fun subir(context: Context) {
        val trabajo = OneTimeWorkRequestBuilder<SubirRutasWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        // REPLACE: si estaba esperando para reintentar, no hay que esperar más
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(TRABAJO, ExistingWorkPolicy.REPLACE, trabajo)
    }

    fun subirSiHay(context: Context) {
        if (almacen(context).de(SessionManager(context).obtenerEmail()).any { it.enMarcha }) subir(context)
    }

    fun estado(context: Context): LiveData<List<WorkInfo>> =
        WorkManager.getInstance(context.applicationContext).getWorkInfosForUniqueWorkLiveData(TRABAJO)

    fun hayInternet(context: Context): Boolean =
        context.getSystemService(ConnectivityManager::class.java).activeNetwork != null

    fun borrarDe(context: Context, email: String) {
        val almacen = almacen(context)
        almacen.de(email).forEach { almacen.borrar(it.clave) }
    }
}

class SubirRutasWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    private companion object {
        /** Al reemplazar un trabajo, el anterior puede seguir a mitad de una subida: se espera a que acabe. */
        val turno = Any()
    }

    override fun doWork(): Result = synchronized(turno) {
        val sesion = SessionManager(applicationContext)
        val token = sesion.obtenerToken() ?: return Result.success() // se vuelve a intentar al entrar
        val almacen = RutasPendientes.almacen(applicationContext)
        var hechas = 0
        val quedan = SubidaPendientes(almacen, ServidorRutasApi("Bearer $token")).subir(
            sesion.obtenerEmail(),
            parar = { isStopped },
            alAvanzar = { setProgressAsync(workDataOf("hechas" to ++hechas)) }
        )
        if (quedan) Result.retry() else Result.success()
    }
}

private class ServidorRutasApi(private val token: String) : ServidorRutas {

    override fun guardar(ruta: NuevaRutaRequest): Respuesta =
        pedir(RetrofitClient.api.guardarRuta(token, ruta)) { Respuesta.Bien(it ?: return@pedir Respuesta.Reintentar) }

    override fun cuantasFotos(id: Long): Int? = try {
        val respuesta = RetrofitClient.api.obtenerFotosRuta(token, id).execute()
        // La han borrado desde otro sitio: se sigue, y al subir la foto se verá que ya no está
        if (respuesta.code() == 404) 0 else respuesta.body()?.size
    } catch (_: IOException) {
        null
    }

    override fun subirFoto(id: Long, foto: File): Respuesta =
        pedir(RetrofitClient.api.subirFotoRuta(token, id, SubidaFotos.parte(foto))) { Respuesta.Bien() }

    override fun eliminar(clave: String, id: Long?): Respuesta {
        val suya = id ?: try {
            val respuesta = RetrofitClient.api.obtenerMisRutas(token).execute()
            if (!respuesta.isSuccessful) return Respuesta.de(respuesta.code())
            respuesta.body()?.find { it.claveSubida == clave }?.id ?: return Respuesta.Bien()
        } catch (_: IOException) {
            return Respuesta.Reintentar
        }
        return pedir(RetrofitClient.api.eliminarRuta(token, suya)) { Respuesta.Bien() }
    }

    override fun publicar(id: Long, ensenarInclinacion: Boolean): Respuesta =
        enComunidad(RetrofitClient.comunidad.publicar(id, Publicar(ensenarInclinacion)))

    override fun dejarDePublicar(id: Long): Respuesta = enComunidad(RetrofitClient.comunidad.dejarDePublicar(id))

    /** Comunidad usa la sesión de ahora: si ha salido o ha entrado otra cuenta, se espera a que vuelva la suya. */
    private fun <T> enComunidad(llamada: Call<T>): Respuesta {
        if (!mismaSesion()) return Respuesta.SinSesion
        val respuesta = try {
            llamada.execute().code()
        } catch (_: IOException) {
            return Respuesta.Reintentar
        }
        return when {
            respuesta in 200..299 -> {
                Comunidad.feedViejo = true
                Respuesta.Bien()
            }
            // Para otra cuenta la ruta tampoco existe
            !mismaSesion() -> Respuesta.SinSesion
            respuesta == 404 -> Respuesta.NoExiste
            else -> Respuesta.de(respuesta)
        }
    }

    private fun mismaSesion() = "Bearer ${TrackifyApp.token()}" == token

    private fun <T> pedir(llamada: Call<T>, bien: (T?) -> Respuesta): Respuesta = try {
        val respuesta = llamada.execute()
        if (respuesta.isSuccessful) bien(respuesta.body()) else Respuesta.de(respuesta.code())
    } catch (_: IOException) {
        Respuesta.Reintentar
    }
}

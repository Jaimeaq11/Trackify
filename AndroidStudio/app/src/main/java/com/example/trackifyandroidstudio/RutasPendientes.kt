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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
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

    /** Las de la cuenta que ha entrado. */
    fun lista(context: Context): List<RutaPendiente> = almacen(context).de(SessionManager(context).obtenerEmail())

    /** Guarda la ruta en el móvil con sus fotos. [alTerminar]: cuántas fotos no se pudieron leer, o null si no se pudo guardar. */
    fun guardar(
        context: Context,
        ruta: NuevaRutaRequest,
        fotos: List<Uri>,
        idServidor: Long? = null,
        fotosSubidas: Int = 0,
        alTerminar: (Int?) -> Unit
    ) {
        val app = context.applicationContext
        val email = SessionManager(app).obtenerEmail()
        thread {
            val almacen = almacen(app)
            val clave = ruta.claveSubida.orEmpty()
            val ilegibles = try {
                val fallidas = fotos.withIndex().count { (i, uri) ->
                    val bytes = runCatching { SubidaFotos.comprimir(app, uri) }.getOrNull()
                    if (bytes != null) almacen.ficheroFoto(clave, i).writeBytes(bytes)
                    bytes == null
                }
                almacen.guardar(ruta, email, idServidor, fotosSubidas)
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
        if (lista(context).any { !it.rechazada }) subir(context)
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

    override fun subirFoto(id: Long, foto: File): Respuesta = pedir(
        RetrofitClient.api.subirFotoRuta(
            token, id, MultipartBody.Part.createFormData("foto", "foto.jpg", foto.asRequestBody("image/jpeg".toMediaType()))
        )
    ) { Respuesta.Bien() }

    private fun <T> pedir(llamada: Call<T>, bien: (T?) -> Respuesta): Respuesta = try {
        val respuesta = llamada.execute()
        if (respuesta.isSuccessful) bien(respuesta.body()) else Respuesta.de(respuesta.code())
    } catch (_: IOException) {
        Respuesta.Reintentar
    }
}

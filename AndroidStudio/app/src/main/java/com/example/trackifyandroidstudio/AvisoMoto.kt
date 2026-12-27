package com.example.trackifyandroidstudio

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.TaskStackBuilder
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.io.IOException
import java.time.Duration
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Para quien se saltó la moto en la bienvenida: una tarjeta en el detalle de sus rutas y una sola notificación al
 * día siguiente. Nunca al iniciar una ruta: Iniciar es para salir ya.
 */
object AvisoMoto {

    private const val TRABAJO = "aviso_moto"
    private const val CANAL = "tu_moto"
    private const val ID_NOTIFICACION = 4
    const val EMAIL = "email"

    /** En el detalle de una ruta. [motos] null = no se sabe si tiene: mejor no decir nada. */
    fun saleEnRuta(motoDeLaRuta: Long?, motos: List<Long>?, cerrado: Boolean): Boolean =
        motoDeLaRuta == null && motos?.isEmpty() == true && !cerrado

    /** Al día siguiente, a las 18:00. */
    fun espera(ahora: LocalDateTime): Duration =
        Duration.between(ahora, ahora.toLocalDate().plusDays(1).atTime(18, 0))

    /** Android puede retrasar el trabajo: de noche no se manda. */
    fun esBuenaHora(ahora: LocalDateTime): Boolean = ahora.hour in 10..20

    fun programar(context: Context) {
        val trabajo = OneTimeWorkRequestBuilder<AvisoMotoWorker>()
            .setInitialDelay(espera(LocalDateTime.now()).toMillis(), TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 1, TimeUnit.HOURS)
            .setInputData(workDataOf(EMAIL to SessionManager(context).obtenerEmail()))
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(TRABAJO, ExistingWorkPolicy.REPLACE, trabajo)
    }

    /** Ya tiene moto: ni la notificación puesta ni la que estuviera por salir. */
    fun quitar(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(TRABAJO)
        NotificationManagerCompat.from(context).cancel(ID_NOTIFICACION)
    }

    fun notificar(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        // En su propio canal: se puede quitar sin perder los avisos de la ruta
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CANAL, "Tu moto", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Recordatorio para añadir tu moto"
            }
        )
        val abrir = TaskStackBuilder.create(context)
            .addNextIntent(Intent(context, MainActivity::class.java))
            .addNextIntent(Intent(context, MotoFormActivity::class.java))
            .getPendingIntent(ID_NOTIFICACION, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val texto = "Añádela y verás cuántos km haces con ella."
        NotificationManagerCompat.from(context).notify(
            ID_NOTIFICACION,
            NotificationCompat.Builder(context, CANAL)
                .setSmallIcon(R.drawable.ic_moto)
                .setContentTitle("¿Qué moto llevas?")
                .setContentText(texto)
                .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
                .setContentIntent(abrir)
                .setAutoCancel(true)
                .build()
        )
    }
}

class AvisoMotoWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result {
        val sesion = SessionManager(applicationContext)
        val token = sesion.obtenerToken()
        val email = sesion.obtenerEmail()
        if (token == null || email != inputData.getString(AvisoMoto.EMAIL)) return Result.success()
        if (Ajustes.avisoMotoCerrado(applicationContext, email)) return Result.success()
        if (GrabacionRuta.hayRuta || !AvisoMoto.esBuenaHora(LocalDateTime.now())) return Result.retry()

        // Puede haberla añadido en la web
        val motos = try {
            RetrofitClient.api.obtenerMotos("Bearer $token").execute().body()?.map { it.id }
        } catch (_: IOException) {
            null
        } ?: sesion.obtenerMotos() ?: return Result.retry()
        if (motos.isEmpty()) AvisoMoto.notificar(applicationContext)
        return Result.success()
    }
}

package com.example.trackifyandroidstudio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Servicio en primer plano mientras se graba una ruta.
 *
 * No tiene lógica propia: su notificación hace que Android no mate el proceso con la pantalla
 * apagada o la app cerrada, así la fuente de la ruta (dispositivo o móvil) y GrabacionRuta siguen funcionando.
 * Si aun así el sistema mata el proceso, START_STICKY lo vuelve a levantar y se reconecta solo.
 */
class GrabacionService : Service(), ObservadorFuente {

    companion object {
        private const val CANAL = "grabacion_ruta"
        private const val ID_NOTIFICACION = 1

        fun arrancar(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, GrabacionService::class.java))
            } catch (_: Exception) {
                // Android 12+ no deja arrancarlo desde segundo plano; se arranca al volver a la app
            }
        }

        fun parar(context: Context) {
            context.stopService(Intent(context, GrabacionService::class.java))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val canal = NotificationChannel(CANAL, "Grabación de ruta", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Aviso fijo mientras se graba una ruta"
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Si el sistema reinició el proceso, la ruta se vuelve a cargar del disco
        GrabacionRuta.inicializar(this)

        // startForeground es obligatorio tras startForegroundService, aunque luego se pare
        try {
            val fuente = GrabacionRuta.fuente ?: ConexionBle
            val notificacion = crearNotificacion(fuente)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(ID_NOTIFICACION, notificacion, fuente.tipoServicio)
            } else {
                startForeground(ID_NOTIFICACION, notificacion)
            }
        } catch (_: Exception) {
            // Sin el permiso de la fuente (Bluetooth o ubicación) Android no deja usar este tipo de servicio
            stopSelf()
            return START_NOT_STICKY
        }

        if (!GrabacionRuta.grabando) {
            stopSelf()
            return START_NOT_STICKY
        }

        GrabacionRuta.fuente?.añadirObservador(this)
        GrabacionRuta.reconectarSiHaceFalta()
        return START_STICKY
    }

    override fun onDestroy() {
        GrabacionRuta.fuente?.quitarObservador(this)
        ConexionBle.quitarObservador(this)
        super.onDestroy()
    }

    /** El texto de la notificación refleja el estado de la fuente (conectado, reconectando, esperando GPS…). */
    override fun onEstadoFuente(fuente: FuenteTelemetria) {
        getSystemService(NotificationManager::class.java).notify(ID_NOTIFICACION, crearNotificacion(fuente))
    }

    private fun crearNotificacion(fuente: FuenteTelemetria): Notification {
        // Abre la app como el icono del launcher: vuelve a la pantalla existente sin duplicarla
        val abrirApp = packageManager.getLaunchIntentForPackage(packageName)
            ?: Intent(this, LoginActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, abrirApp, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val texto = if (fuente.lista) "Registrando inclinación y velocidad" else fuente.textoEstado

        return NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(R.drawable.ic_telemetry)
            .setContentTitle("Grabando ruta")
            .setContentText(texto)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            // Cronómetro en vivo de la propia notificación, sin tener que actualizarla cada segundo
            .setUsesChronometer(true)
            .setShowWhen(true)
            .setWhen(System.currentTimeMillis() - GrabacionRuta.segundos * 1000)
            .build()
    }
}

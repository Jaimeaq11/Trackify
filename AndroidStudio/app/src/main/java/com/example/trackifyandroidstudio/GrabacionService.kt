package com.example.trackifyandroidstudio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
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
        private const val CANAL_PARADA = "grabacion_parada"
        private const val ID_NOTIFICACION_PARADA = 2
        private const val CANAL_SIN_GPS = "grabacion_sin_gps"
        private const val ID_NOTIFICACION_SIN_GPS = 3
        private const val ESPERA_CIERRE_MS = 1_000L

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
        val canalParada = NotificationChannel(CANAL_PARADA, "Grabación parada", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Aviso si Android para la grabación de una ruta con el móvil"
        }
        val canalSinGps = NotificationChannel(CANAL_SIN_GPS, "Sin señal GPS", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Aviso si la ruta lleva varios minutos sin señal GPS"
        }
        getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(canal, canalParada, canalSinGps))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Si el sistema reinició el proceso, la ruta se vuelve a cargar del disco
        GrabacionRuta.inicializar(this)
        val relanzadoConMovil = avisarParadaAlRelanzar(intent == null, GrabacionRuta.grabando, GrabacionRuta.origen)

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
            // Sin el permiso de la fuente (Bluetooth o ubicación) Android no deja usar este tipo de servicio.
            // Con el móvil también pasa si Android relanza el servicio en segundo plano: el GPS solo se
            // puede pedir con la app abierta, así que se avisa y la ruta sigue al volver a abrirla.
            if (GrabacionRuta.grabando && GrabacionRuta.origen == Origen.MOVIL) avisarGrabacionParada()
            stopSelf()
            return START_NOT_STICKY
        }

        if (relanzadoConMovil) {
            // En Android 11–13 startForeground no falla, pero el GPS no llegaría: se avisa igual
            avisarGrabacionParada()
            stopSelf()
            return START_NOT_STICKY
        }

        if (!GrabacionRuta.grabando) {
            stopSelf()
            return START_NOT_STICKY
        }

        quitarAvisoParada() // vuelve a grabar: el aviso de un cierre anterior ya no vale
        GrabacionRuta.alCambiarParada = { GrabacionRuta.fuente?.let { onEstadoFuente(it) } }
        GrabacionRuta.alCambiarSinGps = { avisarSinGps() }
        GrabacionRuta.fuente?.añadirObservador(this)
        GrabacionRuta.reconectarSiHaceFalta()
        return START_STICKY
    }

    /**
     * Han quitado la app de las abiertas. El "limpiar todo" de Xiaomi mata entonces también el servicio, en
     * ~0,1 s y sin más avisos: esta es la última ocasión de decirlo. Si al segundo sigue viva (p. ej. al
     * deslizarla), la grabación sigue y el aviso se quita; por eso va sin sonido.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (!GrabacionRuta.grabando) return
        avisarGrabacionParada(silencioso = true)
        Handler(Looper.getMainLooper()).postDelayed({ quitarAvisoParada() }, ESPERA_CIERRE_MS)
    }

    override fun onDestroy() {
        GrabacionRuta.alCambiarParada = null
        GrabacionRuta.alCambiarSinGps = null
        getSystemService(NotificationManager::class.java).cancel(ID_NOTIFICACION_SIN_GPS)
        dejarDormir()
        GrabacionRuta.fuente?.quitarObservador(this)
        // La fuente ya puede ser null al terminar la ruta: se quita de las dos por si acaso
        ConexionBle.quitarObservador(this)
        SensoresMovil.quitarObservador(this)
        super.onDestroy()
    }

    /** El texto de la notificación refleja el estado de la fuente (conectado, reconectando, esperando GPS…). */
    override fun onEstadoFuente(fuente: FuenteTelemetria) {
        if (GrabacionRuta.grabando && (fuente.origen == Origen.MOVIL || !fuente.lista)) mantenerDespierto() else dejarDormir()
        getSystemService(NotificationManager::class.java).notify(ID_NOTIFICACION, crearNotificacion(fuente))
    }

    /**
     * Con el móvil el giróscopo no despierta al procesador: con la pantalla apagada muchos móviles
     * se duermen entre dato y dato del GPS y se perderían tumbadas. Con el dispositivo solo hace falta
     * mientras no está conectado (p. ej. sin corriente en una parada), para volver a buscarlo a tiempo:
     * conectado, cada dato que llega por Bluetooth ya lo despierta.
     */
    private var wakeLock: PowerManager.WakeLock? = null

    private fun mantenerDespierto() {
        if (wakeLock?.isHeld == true) return
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Trackify:grabacionMovil")
            .apply { acquire(12 * 60 * 60 * 1000L) } // tope de 12 h por si algo falla
    }

    private fun dejarDormir() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
    }

    private fun avisarGrabacionParada(silencioso: Boolean = false) {
        val notificacion = NotificationCompat.Builder(this, CANAL_PARADA)
            .setSmallIcon(R.drawable.ic_telemetry)
            .setContentTitle("La grabación se ha parado")
            .setContentText("Abre Trackify para seguir")
            .setContentIntent(abrirAppIntent())
            .setAutoCancel(true)
            .setSilent(silencioso)
            .build()
        try {
            getSystemService(NotificationManager::class.java).notify(ID_NOTIFICACION_PARADA, notificacion)
        } catch (_: SecurityException) {
            // Sin permiso de notificaciones no se puede avisar; la ruta sigue en disco igualmente
        }
    }

    /** Suena una vez, para enterarse antes de volver con media ruta sin mapa; al volver la señal se quita solo. */
    private fun avisarSinGps() {
        val avisos = getSystemService(NotificationManager::class.java)
        val desde = GrabacionRuta.sinGpsDesdeMs
        if (desde == null) {
            avisos.cancel(ID_NOTIFICACION_SIN_GPS)
            return
        }
        val texto = textoSinGps(GrabacionRuta.origen, ubicacionApagada = GrabacionRuta.fuente?.apagada == true)
        val notificacion = NotificationCompat.Builder(this, CANAL_SIN_GPS)
            .setSmallIcon(R.drawable.ic_telemetry)
            .setContentTitle(tituloSinGps(desde))
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setContentIntent(abrirAppIntent())
            .setAutoCancel(true)
            .build()
        try {
            avisos.notify(ID_NOTIFICACION_SIN_GPS, notificacion)
        } catch (_: SecurityException) {
            // Sin permiso de notificaciones: en la pantalla de la ruta también sale "Esperando señal GPS…"
        }
    }

    private fun quitarAvisoParada() =
        getSystemService(NotificationManager::class.java).cancel(ID_NOTIFICACION_PARADA)

    private fun abrirAppIntent(): PendingIntent {
        // Abre la app como el icono del launcher: vuelve a la pantalla existente sin duplicarla
        val abrirApp = packageManager.getLaunchIntentForPackage(packageName)
            ?: Intent(this, LoginActivity::class.java)
        return PendingIntent.getActivity(
            this, 0, abrirApp, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun crearNotificacion(fuente: FuenteTelemetria): Notification {
        val pendingIntent = abrirAppIntent()
        val enParada = GrabacionRuta.enParada && !fuente.apagada
        val noCerrar = "No cierres la app hasta terminar la ruta. Puedes apagar la pantalla."
        // Plegada solo cabe una línea; desplegada se lee entero
        val texto = when {
            enParada -> "${Formato.enMarcha(GrabacionRuta.segundos)} en marcha. Se reanudará cuando arranques. ${avisoEnParada(fuente.origen)}."
            fuente.lista -> "No cierres la app"
            else -> fuente.textoEstado
        }
        val textoLargo = when {
            enParada -> texto
            fuente.lista -> noCerrar
            else -> "$texto\n$noCerrar"
        }

        return NotificationCompat.Builder(this, CANAL)
            .setSmallIcon(R.drawable.ic_telemetry)
            .setContentTitle(if (enParada) "Ruta en pausa" else "Grabando ruta")
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(textoLargo))
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            // Cronómetro en vivo de la propia notificación, sin tener que actualizarla cada segundo
            // (es el tiempo total: el de en marcha se para en las paradas y el cronómetro daría un salto)
            .setUsesChronometer(true)
            .setShowWhen(true)
            .setWhen(System.currentTimeMillis() - GrabacionRuta.segundosTotales * 1000)
            .build()
    }
}

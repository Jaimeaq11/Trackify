package com.example.trackifyandroidstudio

import android.content.Context
import com.google.gson.Gson
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ruta en curso, independiente de las pantallas.
 *
 * Recibe la telemetría de la fuente de la ruta (dispositivo o móvil), guarda 1 punto cada 2 s y lo escribe también en disco,
 * de forma que si la app se cierra o Android mata el proceso, la ruta se recupera al volver
 * (y si se estaba grabando, sigue grabando).
 *
 * Estados: grabando → (Finalizar) pendiente → (Guardar / Descartar) sin ruta.
 */
object GrabacionRuta : ObservadorFuente {

    private const val PREFS = "ruta_en_curso"
    private const val FICHERO_PUNTOS = "ruta_en_curso.jsonl"
    private const val INTERVALO_PUNTO_MS = 2_000L
    // Si la app se reabre mucho después del último punto (p. ej. al día siguiente),
    // la ruta no se reanuda sola: queda pendiente de guardar o descartar
    private const val MAX_HUECO_REANUDAR_MS = 30 * 60_000L
    private const val VELOCIDAD_MIN_KMH = 3.0

    private lateinit var appContext: Context
    private val gson = Gson()
    private val formatoFechaHoraPunto = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
    private val formatoSoloHora = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    /** Lo usa la pantalla de telemetría para repintarse cuando cambia el estado de la ruta. */
    var alCambiar: (() -> Unit)? = null

    var grabando = false
        private set
    /** Parada pero todavía sin guardar en el servidor (diálogo abierto, subida fallida o recuperada). */
    var pendiente = false
        private set
    /**
     * Subiéndose al servidor. Va aquí y no en la pantalla porque esta se puede rehacer a mitad de
     * la subida (cambio de tema, giro) y no debe dejar guardar la ruta dos veces.
     */
    var subiendo = false
        set(valor) {
            field = valor
            notificar()
        }
    /** true si al arrancar la app se encontró en disco una ruta pendiente; la pantalla avisa una vez. */
    var recuperadaPendiente = false

    var horaInicio = ""
        private set
    private val puntos = mutableListOf<PuntoRequest>()
    // El tiempo se cuenta con el reloj del sistema para que sobreviva a que se cierre la app
    private var acumuladoMs = 0L   // tramos anteriores (antes de pausar)
    private var inicioTramoMs = 0L // cuándo empezó el tramo actual
    private var ultimoPuntoMs = 0L

    val listaPuntos: List<PuntoRequest> get() = puntos.toList()

    /** Con qué se graba la ruta en curso (null si no hay ruta). Se guarda en disco con ella. */
    var origen: Origen? = null
        private set

    /**
     * Dispositivo con el que se graba: el servidor saca de él la moto. Se guarda en disco con la ruta,
     * porque al recuperarla (app cerrada) puede que ya no se esté conectado a él.
     */
    var serie: String? = null
        private set

    /** La fuente de la ruta en curso. */
    val fuente: FuenteTelemetria? get() = origen?.let { fuentePara(it) }

    /** Mayor tumbada a cada lado: se mira en cada lectura, no solo en el punto de cada 2 s. */
    val maximos = MaximosLado()
    private val picoEntrePuntos = PicoEntrePuntos()

    val segundos: Long
        get() {
            val tramoActual = if (grabando) max(0L, System.currentTimeMillis() - inicioTramoMs) else 0L
            return (acumuladoMs + tramoActual) / 1000
        }

    fun inicializar(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        ConexionBle.inicializar(appContext)
        SensoresMovil.inicializar(appContext)
        // Solo se busca el dispositivo sin parar si la ruta se graba con él
        ConexionBle.mantenerConexion = { mantenerConexionPara(grabando, origen) }
        cargarDeDisco()
        fuente?.añadirObservador(this)
    }

    private fun fuentePara(origen: Origen): FuenteTelemetria = when (origen) {
        Origen.DISPOSITIVO -> ConexionBle
        Origen.MOVIL -> SensoresMovil
    }

    /** Deja de escuchar la fuente anterior y escucha la de [nuevo]. */
    private fun cambiarOrigen(nuevo: Origen?) {
        fuente?.quitarObservador(this)
        origen = nuevo
        fuente?.añadirObservador(this)
    }

    // ---------- Acciones ----------

    fun iniciar(origen: Origen) {
        cambiarOrigen(origen)
        serie = serieDeLaRuta(origen, guardada = null, conectada = ConexionBle.serieConectada)
        puntos.clear()
        maximos.reiniciar()
        picoEntrePuntos.tomar()
        ficheroPuntos().delete()
        acumuladoMs = 0L
        ultimoPuntoMs = 0L
        horaInicio = formatoSoloHora.format(Date())
        inicioTramoMs = System.currentTimeMillis()
        grabando = true
        pendiente = false
        guardarEstado()
        fuente?.empezar()
        GrabacionService.arrancar(appContext)
        notificar()
    }

    /** Al pulsar Finalizar: el tiempo se para mientras se decide qué hacer con la ruta. */
    fun pausar() {
        if (!grabando) return
        acumuladoMs += max(0L, System.currentTimeMillis() - inicioTramoMs)
        grabando = false
        pendiente = true
        guardarEstado()
        fuente?.parar()
        GrabacionService.parar(appContext)
        notificar()
    }

    fun reanudar() {
        if (!pendiente) return
        inicioTramoMs = System.currentTimeMillis()
        grabando = true
        pendiente = false
        guardarEstado()
        GrabacionService.arrancar(appContext)
        reconectarSiHaceFalta()
        notificar()
    }

    /** Tras guardar la ruta en el servidor o descartarla. */
    fun terminar() {
        grabando = false
        pendiente = false
        recuperadaPendiente = false
        puntos.clear()
        maximos.reiniciar()
        acumuladoMs = 0L
        ultimoPuntoMs = 0L
        horaInicio = ""
        ficheroPuntos().delete()
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        fuente?.parar()
        cambiarOrigen(null)
        serie = null
        GrabacionService.parar(appContext)
        notificar()
    }

    /** Al abrir la pantalla con una ruta grabándose (p. ej. tras cerrar la app): servicio y conexión en marcha. */
    fun asegurarEnMarcha() {
        if (!grabando) return
        GrabacionService.arrancar(appContext)
        reconectarSiHaceFalta()
    }

    /** Con la ruta grabándose, la fuente se pone a dar datos si no lo estaba (reconectar, sensores…). */
    fun reconectarSiHaceFalta() {
        if (grabando) fuente?.empezar()
    }

    fun distanciaKm(): Double = calcularDistanciaKm(puntos)

    // ---------- Telemetría ----------

    override fun onTelemetria(telemetria: Telemetria) {
        if (!grabando) return
        // Cada dato cuenta para los máximos y para el pico del próximo punto (con el dispositivo,
        // también el pico de 2 s del firmware), así no se pierde ninguna tumbada entre puntos
        maximos.registrar(telemetria.inclinacion)
        maximos.registrar(telemetria.maxInclinacion2s)
        picoEntrePuntos.registrar(telemetria)
        val ahora = System.currentTimeMillis()
        // Se registra 1 punto cada 2 s con el pico de inclinación desde el punto anterior
        if (ultimoPuntoMs != 0L && ahora - ultimoPuntoMs < INTERVALO_PUNTO_MS) return
        ultimoPuntoMs = ahora

        val punto = puntoDesde(telemetria, picoEntrePuntos.tomar(), formatoFechaHoraPunto.format(Date(ahora)))
        puntos.add(punto)
        try {
            ficheroPuntos().appendText(gson.toJson(punto) + "\n")
        } catch (_: Exception) {
            // Sin espacio en disco: la ruta sigue en memoria igualmente
        }
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong("ultimoPuntoMs", ahora)
            .putFloat("maxIzquierda", maximos.izquierda.toFloat())
            .putFloat("maxDerecha", maximos.derecha.toFloat())
            .apply()
    }

    // ---------- Disco ----------

    private fun ficheroPuntos() = File(appContext.filesDir, FICHERO_PUNTOS)

    private fun guardarEstado() {
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("grabando", grabando)
            .putBoolean("pendiente", pendiente)
            .putString("horaInicio", horaInicio)
            .putLong("acumuladoMs", acumuladoMs)
            .putLong("inicioTramoMs", inicioTramoMs)
            .putString("origen", origen?.name)
            .putString("serie", serie)
            .putFloat("maxIzquierda", maximos.izquierda.toFloat())
            .putFloat("maxDerecha", maximos.derecha.toFloat())
            .commit()
    }

    private fun cargarDeDisco() {
        val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        grabando = prefs.getBoolean("grabando", false)
        pendiente = prefs.getBoolean("pendiente", false)
        if (!grabando && !pendiente) return

        horaInicio = prefs.getString("horaInicio", "").orEmpty()
        acumuladoMs = prefs.getLong("acumuladoMs", 0L)
        inicioTramoMs = prefs.getLong("inicioTramoMs", System.currentTimeMillis())
        // Rutas en curso de antes de existir el modo móvil: se grababan con el dispositivo
        origen = origenDesdeTexto(prefs.getString("origen", null)) ?: Origen.DISPOSITIVO
        serie = prefs.getString("serie", null)
        maximos.restaurar(
            prefs.getFloat("maxIzquierda", 0f).toDouble(),
            prefs.getFloat("maxDerecha", 0f).toDouble()
        )

        puntos.clear()
        try {
            ficheroPuntos().takeIf { it.exists() }?.forEachLine { linea ->
                // La última línea puede quedar a medias si el proceso murió escribiéndola
                runCatching { gson.fromJson(linea, PuntoRequest::class.java) }.getOrNull()?.let { puntos.add(it) }
            }
        } catch (_: Exception) {
        }

        if (grabando) {
            val ultimaActividad = max(prefs.getLong("ultimoPuntoMs", 0L), inicioTramoMs)
            if (System.currentTimeMillis() - ultimaActividad > MAX_HUECO_REANUDAR_MS) {
                // El tiempo cuenta solo hasta el último punto, no las horas que estuvo cerrada
                acumuladoMs += max(0L, ultimaActividad - inicioTramoMs)
                grabando = false
                pendiente = true
                guardarEstado()
            }
        }
        recuperadaPendiente = pendiente
    }

    private fun notificar() {
        alCambiar?.invoke()
    }

    fun calcularDistanciaKm(puntos: List<PuntoRequest>): Double {
        var totalKm = 0.0
        for (i in 0 until puntos.size - 1) {
            val p1 = puntos[i]
            val p2 = puntos[i + 1]
            // Puntos sin señal GPS (0,0) no cuentan
            if ((p1.latitud == 0.0 && p1.longitud == 0.0) || (p2.latitud == 0.0 && p2.longitud == 0.0)) continue
            // Parado (semáforo, gasolinera…) el GPS "baila" unos metros y sumaba distancia falsa
            if (p1.velocidad < VELOCIDAD_MIN_KMH && p2.velocidad < VELOCIDAD_MIN_KMH) continue

            val r = 6371.0
            val dLat = Math.toRadians(p2.latitud - p1.latitud)
            val dLon = Math.toRadians(p2.longitud - p1.longitud)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                    cos(Math.toRadians(p1.latitud)) * cos(Math.toRadians(p2.latitud)) *
                    sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            totalKm += r * c
        }
        return (totalKm * 100).roundToInt() / 100.0
    }
}

/** Punto que se guarda cada 2 s: el pico de inclinación desde el punto anterior, sin signo. */
fun puntoDesde(telemetria: Telemetria, pico: Double, hora: String) = PuntoRequest(
    latitud = telemetria.latitud,
    longitud = telemetria.longitud,
    velocidad = telemetria.velocidad,
    inclinacion = abs(pico),
    hora = hora
)

/** La tumbada de más magnitud (con signo) desde que se tomó el último punto. */
class PicoEntrePuntos {
    private var pico = 0.0

    fun registrar(telemetria: Telemetria) {
        for (valor in listOf(telemetria.inclinacion, telemetria.maxInclinacion2s)) {
            if (valor.isFinite() && abs(valor) > abs(pico)) pico = valor
        }
    }

    /** Devuelve el pico y empieza de cero para el siguiente punto. */
    fun tomar(): Double = pico.also { pico = 0.0 }
}

/**
 * Android relanza el servicio solo (intent nulo) tras matar la app. Con el móvil el GPS
 * no llega en segundo plano, así que en vez de seguir "grabando" sin datos se avisa y se para.
 */
fun avisarParadaAlRelanzar(intentNulo: Boolean, grabando: Boolean, origen: Origen?): Boolean =
    intentNulo && grabando && origen == Origen.MOVIL

/** Lee el origen guardado en disco; null si no hay o no se reconoce. */
fun origenDesdeTexto(texto: String?): Origen? = Origen.entries.firstOrNull { it.name == texto }

/**
 * Serie con la que se guarda una ruta: la que tenía al empezar. Las grabadas con el móvil no llevan;
 * las de antes de guardarla en disco usan la del dispositivo conectado, si lo hay.
 */
fun serieDeLaRuta(origen: Origen?, guardada: String?, conectada: String?): String? =
    if (origen == Origen.DISPOSITIVO) guardada ?: conectada else null

/** El dispositivo solo se busca y reconecta solo durante una ruta que se graba con él. */
fun mantenerConexionPara(grabando: Boolean, origen: Origen?): Boolean = grabando && origen == Origen.DISPOSITIVO

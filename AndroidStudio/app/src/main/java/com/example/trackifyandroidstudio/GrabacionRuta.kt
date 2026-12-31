package com.example.trackifyandroidstudio

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.gson.Gson
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Ruta en curso, independiente de las pantallas.
 *
 * Recibe la telemetría de la fuente de la ruta (dispositivo o móvil) y guarda 1 punto por segundo
 * (1 por minuto si la moto está parada, ver DetectorParadas). Lo escribe también en disco, de forma
 * que si la app se cierra o Android mata el proceso, la ruta se recupera al volver (y si se estaba
 * grabando, sigue grabando).
 *
 * Estados: grabando → (Finalizar) pendiente → (Guardar / Descartar) sin ruta.
 */
object GrabacionRuta : ObservadorFuente {

    private const val PREFS = "ruta_en_curso"
    private const val FICHERO_PUNTOS = "ruta_en_curso.jsonl"
    private const val INTERVALO_PUNTO_MS = 1_000L // el GPS da un dato por segundo
    private const val INTERVALO_PUNTO_PARADO_MS = 60_000L
    private const val REVISAR_PARADA_MS = 5_000L
    // Si la app se reabre mucho después del último punto (p. ej. al día siguiente),
    // la ruta no se reanuda sola: queda pendiente de guardar o descartar
    private const val MAX_HUECO_REANUDAR_MS = 30 * 60_000L
    // En plena parada (una comida larga) sí es normal que pase más tiempo
    private const val MAX_HUECO_REANUDAR_PARADO_MS = 6 * 60 * 60_000L
    const val VELOCIDAD_MIN_KMH = 3.0

    private lateinit var appContext: Context
    private val gson = Gson()
    private val formatoFechaHoraPunto = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())

    /** Lo usa la pantalla de telemetría para repintarse cuando cambia el estado de la ruta. */
    var alCambiar: (() -> Unit)? = null

    /** Lo usa el servicio para cambiar la notificación al empezar o terminar una parada. */
    var alCambiarParada: (() -> Unit)? = null

    /** Lo usa el servicio para avisar de que falta el GPS, o quitar el aviso. */
    var alCambiarSinGps: (() -> Unit)? = null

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
    /** Grabando, sin guardar o guardándose. */
    val hayRuta: Boolean get() = grabando || pendiente || subiendo

    /** true si al arrancar la app se encontró en disco una ruta pendiente; la pantalla avisa una vez. */
    var recuperadaPendiente = false

    // Se apuntan al iniciar y al finalizar: la ruta puede cruzar la medianoche o guardarse otro día
    private var inicioMs = 0L
    private var finMs = 0L // 0 mientras se graba
    /** Día y horas con los que se guarda la ruta. */
    val horario: HorarioRuta
        get() {
            val ahora = System.currentTimeMillis()
            return horarioDe(inicioMs.takeIf { it > 0L } ?: ahora, finMs.takeIf { it > 0L } ?: ahora)
        }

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

    /** Quién la verá, si ya lo ha elegido. Va en disco con ella: "Solo yo" tiene que seguir ahí pase lo que pase. */
    var visibilidad: Visibilidad? = null
        private set

    /** De quién es la ruta. Null en las empezadas antes de guardarlo. */
    var cuenta: String? = null
        private set

    /** La fuente de la ruta en curso. */
    val fuente: FuenteTelemetria? get() = origen?.let { fuentePara(it) }

    /** Mayor tumbada a cada lado: se mira en cada lectura, no solo en el punto de cada segundo. */
    val maximos = MaximosLado()
    private val picoEntrePuntos = PicoEntrePuntos()

    private val paradas = DetectorParadas()
    private val avisoSinGps = AvisoSinGps()
    /** Desde cuándo falta el GPS, si ya toca avisar. */
    val sinGpsDesdeMs: Long? get() = avisoSinGps.desdeMs
    private val handler by lazy { Handler(Looper.getMainLooper()) }
    /** Con el dispositivo sin corriente no llega ningún dato: hay que mirarlo cada poco. */
    private val revisionParada = object : Runnable {
        override fun run() {
            if (!grabando) return
            if (paradas.revisar(System.currentTimeMillis())) alCambiarDeParada()
            handler.postDelayed(this, REVISAR_PARADA_MS)
        }
    }

    /** La moto está parada: la ruta sigue abierta, con el tiempo en marcha quieto, y continúa sola al arrancar. */
    val enParada: Boolean get() = grabando && paradas.parado

    /** Tiempo en marcha, sin las paradas. */
    val segundos: Long get() = System.currentTimeMillis().let { (totalMs(it) - paradoMs(it)).coerceAtLeast(0L) / 1000 }

    /** Tiempo con las paradas incluidas. */
    val segundosTotales: Long get() = totalMs(System.currentTimeMillis()) / 1000

    /** Una parada dura al menos 2 min; el margen evita que un redondeo parezca una. */
    val huboParadas: Boolean get() = segundosTotales - segundos >= 60

    private fun totalMs(ahora: Long) = acumuladoMs + if (grabando) max(0L, ahora - inicioTramoMs) else 0L

    private fun paradoMs(ahora: Long) = if (grabando) paradas.paradoMs(ahora) else paradas.estado().acumuladoMs

    fun inicializar(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        ConexionBle.inicializar(appContext)
        SensoresMovil.inicializar(appContext)
        // Solo se busca el dispositivo sin parar si la ruta se graba con él
        ConexionBle.mantenerConexion = { mantenerConexionPara(grabando, origen) }
        ConexionBle.buscarConCalma = { enParada }
        cargarDeDisco()
        fuente?.añadirObservador(this)
        vigilarParadas()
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
        visibilidad = null
        cuenta = SessionManager(appContext).obtenerEmail()
        puntos.clear()
        maximos.reiniciar()
        picoEntrePuntos.tomar()
        ficheroPuntos().delete()
        acumuladoMs = 0L
        ultimoPuntoMs = 0L
        inicioTramoMs = System.currentTimeMillis()
        inicioMs = inicioTramoMs
        finMs = 0L
        paradas.iniciar(inicioTramoMs, origen)
        avisoSinGps.reiniciar()
        grabando = true
        pendiente = false
        guardarEstado()
        vigilarParadas()
        fuente?.empezar()
        GrabacionService.arrancar(appContext)
        notificar()
    }

    /** Al pulsar Finalizar: el tiempo se para mientras se decide qué hacer con la ruta. */
    fun pausar() {
        if (!grabando) return
        val ahora = System.currentTimeMillis()
        acumuladoMs += max(0L, ahora - inicioTramoMs)
        paradas.pausar(ahora)
        finMs = ahora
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
        paradas.reanudar(inicioTramoMs)
        avisoSinGps.reiniciar()
        finMs = 0L
        grabando = true
        pendiente = false
        guardarEstado()
        vigilarParadas()
        GrabacionService.arrancar(appContext)
        reconectarSiHaceFalta()
        notificar()
    }

    /** Desde Guardar ruta. Se escribe al momento, por si se cierra la app o se sigue grabando. */
    fun elegirVisibilidad(elegida: Visibilidad) {
        if (!hayRuta) return
        visibilidad = elegida
        cuenta = SessionManager(appContext).obtenerEmail()
        guardarEstado()
    }

    /** Con la ruta ya parada (ver la función del mismo nombre en AlmacenRutas). */
    fun claveDeSubida(email: String): String = claveDeSubida(email, inicioMs, finMs, puntos.size)

    /** Tras guardar la ruta (en el servidor o a la espera de internet) o descartarla. */
    fun terminar() {
        grabando = false
        pendiente = false
        recuperadaPendiente = false
        puntos.clear()
        maximos.reiniciar()
        paradas.iniciar(0L, Origen.MOVIL)
        acumuladoMs = 0L
        ultimoPuntoMs = 0L
        inicioMs = 0L
        finMs = 0L
        ficheroPuntos().delete()
        appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        fuente?.parar()
        cambiarOrigen(null)
        serie = null
        visibilidad = null
        cuenta = null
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

    private fun vigilarParadas() {
        if (!grabando) return
        handler.removeCallbacks(revisionParada)
        handler.postDelayed(revisionParada, REVISAR_PARADA_MS)
    }

    private fun alCambiarDeParada() {
        guardarEstado()
        alCambiarParada?.invoke()
        notificar()
    }

    fun distanciaKm(): Double = calcularDistanciaKm(puntos)

    // ---------- Telemetría ----------

    override fun onTelemetria(telemetria: Telemetria) {
        if (!grabando) return
        // Cada dato cuenta para los máximos (con el dispositivo, también el pico de 2 s del firmware)
        // y para el pico del próximo punto, así no se pierde ninguna tumbada entre puntos
        maximos.registrar(telemetria.inclinacion)
        maximos.registrar(telemetria.maxInclinacion2s)
        picoEntrePuntos.registrar(telemetria)
        val ahora = System.currentTimeMillis()
        if (paradas.dato(ahora, telemetria.velocidad, telemetria.conGps)) alCambiarDeParada()
        if (avisoSinGps.dato(ahora, telemetria.conGps, enParada)) alCambiarSinGps?.invoke()
        // Se registra 1 punto por segundo (1 por minuto en las paradas) con el pico de inclinación desde el anterior
        val intervalo = if (enParada) INTERVALO_PUNTO_PARADO_MS else INTERVALO_PUNTO_MS
        if (ultimoPuntoMs != 0L && ahora - ultimoPuntoMs < intervalo) return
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
            .putLong("inicioMs", inicioMs)
            .putLong("finMs", finMs)
            .putLong("acumuladoMs", acumuladoMs)
            .putLong("inicioTramoMs", inicioTramoMs)
            .putLong("paradaDesdeMs", paradas.estado().desdeMs)
            .putLong("paradoMs", paradas.estado().acumuladoMs)
            .putString("origen", origen?.name)
            .putString("serie", serie)
            .putString("visibilidad", visibilidad?.aTexto())
            .putString("cuenta", cuenta)
            .putFloat("maxIzquierda", maximos.izquierda.toFloat())
            .putFloat("maxDerecha", maximos.derecha.toFloat())
            .commit()
    }

    private fun cargarDeDisco() {
        val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        grabando = prefs.getBoolean("grabando", false)
        pendiente = prefs.getBoolean("pendiente", false)
        if (!grabando && !pendiente) return

        acumuladoMs = prefs.getLong("acumuladoMs", 0L)
        inicioTramoMs = prefs.getLong("inicioTramoMs", System.currentTimeMillis())
        // Rutas en curso de antes de guardar el inicio y el fin: lo más parecido que hay en disco
        inicioMs = prefs.getLong("inicioMs", inicioTramoMs)
        finMs = prefs.getLong("finMs", if (pendiente) prefs.getLong("ultimoPuntoMs", 0L) else 0L)
        // Rutas en curso de antes de existir el modo móvil: se grababan con el dispositivo
        origen = origenDesdeTexto(prefs.getString("origen", null)) ?: Origen.DISPOSITIVO
        serie = prefs.getString("serie", null)
        visibilidad = visibilidadDesdeTexto(prefs.getString("visibilidad", null))
        cuenta = prefs.getString("cuenta", null)
        paradas.restaurar(
            DetectorParadas.Estado(prefs.getLong("paradaDesdeMs", 0L), prefs.getLong("paradoMs", 0L)),
            System.currentTimeMillis(),
            origen ?: Origen.DISPOSITIVO
        )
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
            val maxHueco = if (paradas.parado) MAX_HUECO_REANUDAR_PARADO_MS else MAX_HUECO_REANUDAR_MS
            if (System.currentTimeMillis() - ultimaActividad > maxHueco) {
                // El tiempo cuenta solo hasta el último punto, no las horas que estuvo cerrada
                acumuladoMs += max(0L, ultimaActividad - inicioTramoMs)
                paradas.pausar(ultimaActividad)
                finMs = ultimaActividad
                grabando = false
                pendiente = true
                guardarEstado()
            }
        }
        recuperadaPendiente = pendiente
        if (pendiente && yaApuntada()) terminar()
    }

    /** La app se cerró entre dejarla en la cola y darla por terminada: si se guardara otra vez, se elegiría dos veces quién la ve. */
    private fun yaApuntada(): Boolean {
        val almacen = RutasPendientes.almacen(appContext)
        return listOfNotNull(cuenta, SessionManager(appContext).obtenerEmail())
            .any { almacen.pendiente(claveDeSubida(it)) != null }
    }

    private fun notificar() {
        alCambiar?.invoke()
    }

    fun calcularDistanciaKm(puntos: List<PuntoRequest>): Double {
        var totalKm = 0.0
        for (i in 0 until puntos.size - 1) {
            val p1 = puntos[i]
            val p2 = puntos[i + 1]
            if (!hayGps(p1.latitud, p1.longitud) || !hayGps(p2.latitud, p2.longitud)) continue
            // Parado (semáforo, gasolinera…) el GPS "baila" unos metros y sumaba distancia falsa
            if (p1.velocidad < VELOCIDAD_MIN_KMH && p2.velocidad < VELOCIDAD_MIN_KMH) continue
            val km = kmEntre(p1.latitud, p1.longitud, p2.latitud, p2.longitud)
            if (km <= SALTO_KM) totalKm += km
        }
        return (totalKm * 100).roundToInt() / 100.0
    }
}

/** Día en que empezó la ruta y sus horas, como los espera el servidor. */
data class HorarioRuta(val fecha: String, val horaInicio: String, val horaFin: String)

/** La fecha es la del inicio, aunque la ruta acabe o se guarde otro día. */
fun horarioDe(inicioMs: Long, finMs: Long): HorarioRuta {
    val hora = SimpleDateFormat("HH:mm:ss", Locale.US)
    return HorarioRuta(
        fecha = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(inicioMs)),
        horaInicio = hora.format(Date(inicioMs)),
        horaFin = hora.format(Date(finMs))
    )
}

/** Punto que se guarda cada segundo: el pico de inclinación desde el punto anterior, sin signo, y su lado. */
fun puntoDesde(telemetria: Telemetria, pico: Double, hora: String) = PuntoRequest(
    latitud = telemetria.latitud,
    longitud = telemetria.longitud,
    velocidad = telemetria.velocidad,
    inclinacion = abs(pico),
    hora = hora,
    lado = if (pico > 0) "DERECHA" else if (pico < 0) "IZQUIERDA" else null,
    satelites = telemetria.satelites,
    hdop = telemetria.hdop
)

/**
 * La tumbada de más magnitud (con signo) desde que se tomó el último punto. No usa el pico de 2 s del
 * dispositivo: con un punto por segundo, el mismo pico saldría en dos o tres puntos seguidos.
 */
class PicoEntrePuntos {
    private var pico = 0.0

    fun registrar(telemetria: Telemetria) {
        val valor = telemetria.inclinacion
        if (valor.isFinite() && abs(valor) > abs(pico)) pico = valor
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

/** Aviso durante una parada: qué no hay que apagar para que la ruta siga sola. */
fun avisoEnParada(origen: Origen?): String =
    "No cierres la app ni apagues " + if (origen == Origen.MOVIL) "la ubicación" else "el Bluetooth"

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

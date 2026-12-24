package com.example.trackifyandroidstudio

import androidx.appcompat.content.res.AppCompatResources
import android.graphics.drawable.Drawable
import androidx.core.widget.TextViewCompat
import com.google.android.material.color.MaterialColors
import com.google.android.material.R as M
import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

/**
 * Pantalla de telemetría: solo muestra y manda órdenes.
 * Los datos vienen de la fuente de la ruta (ConexionBle o SensoresMovil) y la ruta vive en
 * GrabacionRuta, así que cerrar esta pantalla (o la app) no corta la grabación.
 * Qué fuente se usa lo decide EleccionFuente al pulsar Iniciar.
 */
class TelemetriaFragment : Fragment(R.layout.fragment_telemetria), ConexionBle.Observador {

    private lateinit var rootView: View
    private lateinit var tvEstado: TextView
    private lateinit var ivConectado: ImageView
    private lateinit var puntosEstado: PuntosAnimados
    private var dialogoConexion: DialogoConexion? = null
    private var busquedaUbicacion: BusquedaUbicacion? = null
    private lateinit var tvAvisoParada: TextView
    private lateinit var tvInclinacion: TextView
    private lateinit var tvLadoInclinacion: TextView
    private lateinit var medidor: MedidorInclinacion
    private lateinit var tvVelocidad: TextView
    private lateinit var tvTiempo: TextView
    private lateinit var tvTiempoTotal: TextView
    private lateinit var tvAyudaIniciar: MaterialButton
    private lateinit var selectorFuente: MaterialButtonToggleGroup
    private lateinit var btnFuenteDispositivo: MaterialButton
    private lateinit var layoutFuente: View
    private lateinit var tvSubestado: TextView
    private lateinit var layoutNumero: View
    private lateinit var layoutSinMedida: View
    private lateinit var tvSinMedidaTitulo: TextView
    private lateinit var tvSinMedidaTexto: TextView
    /** Ha marcado "Dispositivo" sin tener ninguno vinculado: se enseña, pero no se recuerda. */
    private var mirandoDispositivo = false
    private lateinit var layoutEnMarcha: View
    private lateinit var contenido: View
    private lateinit var cifraMaxIzquierda: View
    private lateinit var cifraDistancia: View
    private lateinit var cifraMaxDerecha: View
    private lateinit var avisoBateria: View
    /** Cómo sigue el inicio de la ruta si vuelve del ajuste de batería habiéndolo cambiado. */
    private var alQuitarAhorro: (() -> Unit)? = null
    private lateinit var btnIniciar: MaterialButton
    private lateinit var btnFinalizar: MaterialButton
    private lateinit var vPuntoGrabando: View
    private lateinit var btnMinimizar: View

    private val handler = Handler(Looper.getMainLooper())
    /** Con qué se va a empezar la ruta mientras se piden permisos. */
    private var origenPorEmpezar = Origen.DISPOSITIVO

    // Los permisos se piden en contexto: al pulsar "Conectar dispositivo", no al abrir la app
    private val pedirPermisosLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { resultado ->
        if (resultado.values.all { it }) {
            conectarDispositivo()
        } else {
            mostrarMensaje("Trackify necesita permiso de Bluetooth para conectar con el dispositivo")
        }
    }

    private val activarBluetoothLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK) {
            conectarDispositivo()
        } else {
            mostrarMensaje("Activa el Bluetooth para conectar con el dispositivo")
        }
    }

    // Notificación de "Grabando ruta": si se deniega, la ruta se graba igual (solo no se ve el aviso)
    private val pedirNotificacionesLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { buscarUbicacion(origenPorEmpezar) }

    // La ubicación se pide al pulsar Iniciar con el móvil, solo "mientras se usa la app"
    private val pedirUbicacionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (SensoresMovil.tienePermisos(requireContext())) {
            prepararRutaMovil()
        } else {
            mostrarMensaje(SensoresMovil.textoSinPermiso(requireContext()))
        }
    }

    private val guardarRutaLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado -> alVolverDeGuardar(resultado.data) }

    /** Datos y estado de los sensores del móvil (solo cuando la ruta se graba con él). */
    private val observadorMovil = object : ObservadorFuente {
        override fun onEstadoFuente(fuente: FuenteTelemetria) {
            if (view != null) actualizarPantalla()
        }

        override fun onTelemetria(telemetria: Telemetria) {
            if (GrabacionRuta.origen == Origen.MOVIL) mostrarTelemetria(telemetria)
        }
    }

    private val callbackAtras = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            // Grabando y en Grabar, atrás minimiza; si no, la app pasa a segundo plano
            val principal = activity as? MainActivity
            if (GrabacionRuta.grabando && !isHidden && principal != null) principal.minimizarRuta()
            else activity?.moveTaskToBack(true)
        }
    }

    private val relojCronometro = object : Runnable {
        override fun run() {
            actualizarCronometro()
            if (GrabacionRuta.grabando) handler.postDelayed(this, 1000)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        rootView = view.findViewById(R.id.rootTelemetria)
        tvEstado = view.findViewById(R.id.tvEstado)
        ivConectado = view.findViewById(R.id.ivConectado)
        puntosEstado = PuntosAnimados(tvEstado)
        tvAvisoParada = view.findViewById(R.id.tvAvisoParada)
        tvInclinacion = view.findViewById(R.id.tvInclinacion)
        tvLadoInclinacion = view.findViewById(R.id.tvLadoInclinacion)
        tvSubestado = view.findViewById(R.id.tvSubestado)
        layoutNumero = view.findViewById(R.id.layoutNumero)
        layoutSinMedida = view.findViewById(R.id.layoutSinMedida)
        tvSinMedidaTitulo = view.findViewById(R.id.tvSinMedidaTitulo)
        tvSinMedidaTexto = view.findViewById(R.id.tvSinMedidaTexto)
        medidor = view.findViewById(R.id.medidorInclinacion)
        // El número sigue a la aguja (suavizada), no al dato en bruto: así se lee sin marear
        medidor.alMoverse = { grados -> mostrarInclinacion(grados) }
        tvVelocidad = view.findViewById(R.id.tvVelocidad)
        tvTiempo = view.findViewById(R.id.tvTiempo)
        tvTiempoTotal = view.findViewById(R.id.tvTiempoTotal)
        tvAyudaIniciar = view.findViewById(R.id.tvAyudaIniciar)
        selectorFuente = view.findViewById(R.id.selectorFuente)
        btnFuenteDispositivo = view.findViewById(R.id.btnFuenteDispositivo)
        layoutFuente = view.findViewById(R.id.layoutFuente)
        layoutEnMarcha = view.findViewById(R.id.layoutEnMarcha)
        contenido = view.findViewById(R.id.contenidoGrabar)
        cifraMaxIzquierda = view.findViewById(R.id.cifraMaxIzquierda)
        cifraDistancia = view.findViewById(R.id.cifraDistanciaActual)
        cifraMaxDerecha = view.findViewById(R.id.cifraMaxDerecha)
        avisoBateria = view.findViewById(R.id.avisoBateria)
        view.findViewById<View>(R.id.btnArreglarBateria).setOnClickListener { AhorroBateria.abrirAjuste(requireActivity()) }
        btnIniciar = view.findViewById(R.id.btnIniciar)
        btnFinalizar = view.findViewById(R.id.btnFinalizar)
        vPuntoGrabando = view.findViewById(R.id.vPuntoGrabando)
        btnMinimizar = view.findViewById(R.id.btnMinimizar)
        btnMinimizar.setOnClickListener { (activity as? MainActivity)?.minimizarRuta() }

        selectorFuente.addOnButtonCheckedListener { _, boton, marcado ->
            if (marcado) elegirFuente(if (boton == R.id.btnFuenteMovil) Origen.MOVIL else Origen.DISPOSITIVO)
        }
        btnIniciar.setOnClickListener { iniciarRuta() }
        btnFinalizar.setOnClickListener { finalizarRuta() }
        tvAyudaIniciar.setOnClickListener {
            // "Vincular dispositivo": lleva a Perfil, donde están las motos
            if (SessionManager(requireContext()).obtenerDispositivos().isEmpty() && !GrabacionRuta.grabando) {
                (activity as? MainActivity)?.irAPerfil()
            }
        }

        // Atrás con una ruta en curso: la app pasa a segundo plano (como el botón de inicio)
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, callbackAtras)

        GrabacionRuta.inicializar(requireContext())
        GrabacionRuta.alCambiar = { actualizarPantalla() }
        ConexionBle.añadirObservador(this)
        SensoresMovil.añadirObservador(observadorMovil)
        refrescarMotos()

        // Si la app se cerró con una ruta grabándose, se vuelve a poner en marcha
        GrabacionRuta.asegurarEnMarcha()
        actualizarPantalla()

        if (GrabacionRuta.recuperadaPendiente) {
            GrabacionRuta.recuperadaPendiente = false
            mostrarMensaje("Se ha recuperado una ruta sin guardar. Guárdala o descártala.")
        }
    }

    override fun onPause() {
        super.onPause()
        Animaciones.latido(vPuntoGrabando, false) // nada animándose con la app en segundo plano
        puntosEstado.parar() // al volver, actualizarPantalla() los pone otra vez
    }

    override fun onResume() {
        super.onResume()
        actualizarPantalla()
        if (AhorroBateria.activo(requireContext())) AhorroBateria.comprobarAlVolver(rootView) { quitado ->
            if (!isResumed) return@comprobarAlVolver
            if (quitado) actualizarPantalla()
            seguirSinAhorro(quitado)
        } else seguirSinAhorro(true)
        busquedaUbicacion?.comprobar() // la señal pudo llegar con la app en segundo plano
    }

    override fun onDestroyView() {
        Animaciones.latido(vPuntoGrabando, false)
        handler.removeCallbacks(relojCronometro)
        puntosEstado.parar()
        dialogoConexion?.cerrar()
        dialogoConexion = null
        busquedaUbicacion?.cancelar()
        busquedaUbicacion = null
        ConexionBle.quitarObservador(this)
        SensoresMovil.quitarObservador(observadorMovil)
        GrabacionRuta.alCambiar = null
        super.onDestroyView()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (isAdded && view != null) {
            if (hidden) Animaciones.latido(vPuntoGrabando, false) else actualizarPantalla()
        }
    }

    // ---------- Datos que llegan de ConexionBle ----------

    override fun onEstado(estado: ConexionBle.Estado) {
        if (view == null) return
        dialogoConexion?.pintar(estado)
        actualizarPantalla()
    }

    override fun onTelemetria(telemetria: Telemetria) {
        // Con el móvil elegido (o grabando con él) no se mezclan datos del dispositivo
        if (fuenteActual() != Origen.DISPOSITIVO) return
        mostrarTelemetria(telemetria)
        // El dispositivo no avisa al perder o recuperar la señal: se ve en sus datos
        if (telemetria.conGps != dispositivoConGps) {
            dispositivoConGps = telemetria.conGps
            if (GrabacionRuta.grabando) actualizarPantalla()
        }
    }

    private var dispositivoConGps = false

    /** Cuándo se escribió por última vez el número (con el móvil llegan ~50 datos por segundo). */
    private var ultimoTextoMs = 0L
    private var ultimaVelocidadKmh = 0.0
    private val INTERVALO_TEXTO_MS = 40L // por debajo de los 50 ms del ESP32: pasan todas sus tramas aunque lleguen con algo de vaivén

    private fun mostrarTelemetria(telemetria: Telemetria) {
        if (view == null) return
        // La aguja recibe todos los datos y el número la sigue (alMoverse); la velocidad, como mucho cada 40 ms
        medidor.objetivo = telemetria.inclinacion
        val ahora = android.os.SystemClock.elapsedRealtime()
        if (ahora - ultimoTextoMs < INTERVALO_TEXTO_MS) return
        ultimoTextoMs = ahora
        tvVelocidad.text = Formato.velocidadSinUnidad(telemetria.velocidad)
        ultimaVelocidadKmh = telemetria.velocidad
        if (GrabacionRuta.grabando) pintarMedida()
    }

    /**
     * El número, o en su sitio por qué no lo hay: antes de salir no se mide nada, y la tumbada (con el móvil y
     * con el dispositivo) sale de velocidad × giro, así que por debajo de ~10 km/h (o sin GPS o sin
     * conexión) no se enseña un 0° que no es.
     */
    private fun pintarMedida() {
        val grabando = GrabacionRuta.grabando
        val conMovil = grabando && GrabacionRuta.origen == Origen.MOVIL
        val sinDatos = if (conMovil) !SensoresMovil.lista else !ConexionBle.estaConectado
        val lenta = sinDatos || ultimaVelocidadKmh < CalculoTumbada.VELOCIDAD_MIN_MS * 3.6
        val sinMedida = !grabando || lenta
        medidor.apagado = sinMedida
        layoutSinMedida.visibility = if (sinMedida) View.VISIBLE else View.GONE
        // INVISIBLE y no GONE: la altura del medidor no cambia al cruzar los 10 km/h
        layoutNumero.visibility = if (sinMedida) View.INVISIBLE else View.VISIBLE
        tvSinMedidaTitulo.visibility = if (grabando) View.GONE else View.VISIBLE
        tvSinMedidaTexto.text =
            if (grabando) "Mide desde 10 km/h" else "Se mide en marcha, a partir de 10 km/h"
    }

    /** Grados enteros (con signo) que se ven ahora en el número. */
    private var gradosMostrados = 0

    /**
     * Número en grados enteros (sin signo) y lado de la curva, con lo
     * que marca la aguja. Solo se reescribe cuando cambia el grado entero.
     */
    private fun mostrarInclinacion(grados: Double) {
        val entero = Formato.gradosEnDirecto(grados, gradosMostrados)
        if (entero == gradosMostrados && tvInclinacion.tag != null) return
        gradosMostrados = entero
        tvInclinacion.tag = entero
        val magnitud = kotlin.math.abs(entero)
        val lado = when {
            magnitud < 2 -> "recto"
            entero > 0 -> "a la derecha"
            else -> "a la izquierda"
        }
        tvInclinacion.text = "$magnitud°"
        tvLadoInclinacion.text = lado
        tvInclinacion.contentDescription = if (magnitud < 2) "Inclinación: recto" else
            "Inclinación: $magnitud grados $lado"
    }

    // ---------- Selector Móvil / Dispositivo ----------

    /** Lo marcado en el selector. */
    private fun fuenteElegida(): Origen = EleccionFuente.elegida(
        Ajustes.origenElegido(requireContext()),
        tieneDispositivos(),
        mirandoDispositivo
    )

    private fun tieneDispositivos() = SessionManager(requireContext()).obtenerDispositivos().isNotEmpty()

    /** La de la ruta en curso o, si no hay ninguna, la elegida para la siguiente. */
    private fun fuenteActual(): Origen = GrabacionRuta.origen ?: fuenteElegida()

    private fun elegirFuente(origen: Origen) {
        // También salta al pintar el selector desde código: ahí no hay nada que cambiar
        if (origen == fuenteElegida()) return
        mirandoDispositivo = origen == Origen.DISPOSITIVO && !tieneDispositivos()
        if (!mirandoDispositivo) Ajustes.guardarOrigenElegido(requireContext(), origen)
        // Si estaba buscando el dispositivo, se deja; si ya está conectado, sigue por si vuelve a él
        if (origen == Origen.MOVIL && !ConexionBle.estaConectado) ConexionBle.desconectar()
        medidor.objetivo = 0.0
        tvVelocidad.text = Formato.velocidadSinUnidad(0.0)
        actualizarPantalla()
    }

    /** Refresca en local las motos de la cuenta (para saber si alguna lleva dispositivo). */
    private fun refrescarMotos(despues: (() -> Unit)? = null) {
        val ctx = context ?: return
        val token = SessionManager(ctx).obtenerToken() ?: return
        RetrofitClient.api.obtenerMotos("Bearer $token").enqueue(object : Callback<List<MotoResponse>> {
            override fun onResponse(call: Call<List<MotoResponse>>, response: Response<List<MotoResponse>>) {
                val motos = response.body()
                val c = context
                if (response.isSuccessful && motos != null && c != null) {
                    SessionManager(c).guardarMotos(motos.map { it.id })
                    SessionManager(c).guardarDispositivos(motos.mapNotNull { it.dispositivoSerie }.toSet())
                }
                if (isAdded) {
                    actualizarPantalla() // puede haber cambiado si tiene dispositivo
                    despues?.invoke()
                }
            }

            override fun onFailure(call: Call<List<MotoResponse>>, t: Throwable) {
                if (isAdded) despues?.invoke()
            }
        })
    }

    // ---------- Estado visual ----------

    private fun mostrarMensaje(
        texto: String,
        accion: String? = null,
        duracion: Int = Snackbar.LENGTH_LONG,
        onAccion: (() -> Unit)? = null
    ) {
        if (!isAdded || view == null) return
        val snackbar = Snackbar.make(rootView, texto, duracion).encimaDeLaBarra(activity)
        if (accion != null && onAccion != null) snackbar.setAction(accion) { onAccion() }
        snackbar.show()
    }

    /**
     * Antes de salir el estado es el título de la pantalla, con una línea debajo; con la ruta en marcha
     * es una línea pequeña con un punto de color.
     */
    private fun mostrarEstado(
        texto: String, @ColorRes colorPunto: Int, detalle: String? = null, conectado: Boolean = false
    ) {
        val conRuta = GrabacionRuta.grabando || GrabacionRuta.pendiente || GrabacionRuta.subiendo
        puntosEstado.parar()
        tvEstado.text = texto
        TextViewCompat.setTextAppearance(
            tvEstado,
            if (conRuta) R.style.TextAppearance_Trackify_TitleSmall else R.style.TextAppearance_Trackify_HeadlineSmall
        )
        val error = !conRuta && colorPunto == R.color.md_theme_error
        tvEstado.setTextColor(
            ContextCompat.getColor(requireContext(), if (error) R.color.md_theme_error else R.color.md_theme_onSurface)
        )
        vPuntoGrabando.visibility = if (conRuta) View.VISIBLE else View.GONE
        vPuntoGrabando.backgroundTintList =
            ColorStateList.valueOf(ContextCompat.getColor(requireContext(), colorPunto))
        tvSubestado.text = detalle
        tvSubestado.setCompoundDrawablesRelative(if (conectado) iconoConectado() else null, null, null, null)
        // Antes de salir la línea de debajo siempre ocupa su sitio, tenga texto o no
        tvSubestado.visibility = when {
            detalle != null -> View.VISIBLE
            conRuta -> View.GONE
            else -> View.INVISIBLE
        }
    }

    /** El Bluetooth en azul delante de "Dispositivo conectado", a la altura de la letra. */
    private fun iconoConectado(): Drawable {
        val lado = (16 * resources.displayMetrics.density).toInt()
        return AppCompatResources.getDrawable(requireContext(), R.drawable.ic_bluetooth)!!.mutate().apply {
            setTint(MaterialColors.getColor(tvSubestado, M.attr.colorPrimary))
            setBounds(0, 0, lado, lado)
        }
    }

    /** La línea de arriba: qué pasa ahora mismo. */
    private fun actualizarEstado(conMovil: Boolean, enPausa: Boolean) {
        val fuente: FuenteTelemetria = if (conMovil) SensoresMovil else ConexionBle
        val grabando = GrabacionRuta.grabando
        val sinConexion = !conMovil && !ConexionBle.estaConectado
        val acercate = "Enciende la moto y acércate con el móvil"
        tvAvisoParada.visibility = if (enPausa) View.VISIBLE else View.GONE
        when {
            enPausa -> {
                mostrarEstado("Ruta en pausa", R.color.md_theme_onSurfaceVariant)
                tvAvisoParada.text = "Sigue sola al arrancar. ${avisoEnParada(GrabacionRuta.origen)}."
            }
            GrabacionRuta.subiendo -> mostrarEstado("Guardando la ruta…", R.color.md_theme_onSurfaceVariant)
            GrabacionRuta.pendiente -> mostrarEstado("Ruta sin guardar", R.color.md_theme_error)
            grabando && fuente.lista && !fuente.conGps ->
                mostrarEstado(SensoresMovil.Estado.ESPERANDO_GPS.texto, R.color.md_theme_onSurfaceVariant)
            grabando && fuente.lista -> mostrarEstado("Grabando", R.color.md_theme_error)
            // En marcha se reconecta solo: una línea discreta, sin rojo y sin nada que tocar
            grabando && sinConexion -> {
                val apagado = ConexionBle.apagada
                mostrarEstado(
                    if (apagado) "Bluetooth desactivado" else "Reconectando",
                    R.color.md_theme_onSurfaceVariant
                )
                tvEstado.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_onSurfaceVariant))
                if (!apagado) puntosEstado.mostrar("Reconectando")
            }
            // Antes de salir, los fallos de conexión o ubicación se cuentan en el pop up, no aquí arriba
            sinConexion && tieneDispositivos() -> mostrarEstado(
                "Falta conectar", R.color.md_theme_onSurfaceVariant, acercate
            )
            grabando && fuente.esError -> mostrarEstado(fuente.textoEstado, R.color.md_theme_error)
            grabando -> mostrarEstado(fuente.textoEstado, R.color.md_theme_onSurfaceVariant)
            conMovil -> mostrarEstado("Listo para salir", R.color.estado_listo, "Se graba con el GPS del móvil")
            !tieneDispositivos() -> mostrarEstado(
                "Falta el dispositivo", R.color.md_theme_onSurfaceVariant, "Va montado en la moto y se vincula una vez"
            )
            ConexionBle.estaConectado -> mostrarEstado(
                "Listo para salir", R.color.estado_listo, "Dispositivo conectado", conectado = true
            )
            else -> mostrarEstado("Falta conectar", R.color.md_theme_onSurfaceVariant, acercate)
        }
    }

    /** Azul para guardar; en blanco y negro para finalizar, que en marcha manda el color de la inclinación. */
    private fun pintarBotonFinalizar(texto: String, neutro: Boolean) {
        btnFinalizar.text = texto
        val (fondo, letra) = if (neutro) M.attr.colorOnSurface to M.attr.colorSurface
        else M.attr.colorPrimary to M.attr.colorOnPrimary
        btnFinalizar.backgroundTintList = ColorStateList.valueOf(MaterialColors.getColor(btnFinalizar, fondo))
        btnFinalizar.setTextColor(MaterialColors.getColor(btnFinalizar, letra))
    }

    /** Repinta todo a partir del estado de la conexión y de la ruta. */
    private fun actualizarPantalla() {
        if (!isAdded || view == null) return
        val estado = ConexionBle.estado
        val conectado = ConexionBle.estaConectado
        val grabando = GrabacionRuta.grabando
        val conMovil = fuenteActual() == Origen.MOVIL
        val tieneDispositivos = SessionManager(requireContext()).obtenerDispositivos().isNotEmpty()

        // En una parada manda el aviso de la pausa, salvo que haya algo apagado que el usuario tenga que activar
        val enPausa = GrabacionRuta.enParada && GrabacionRuta.fuente?.apagada == false
        actualizarEstado(conMovil, enPausa)

        // En marcha no hay más que los datos, Finalizar y la flecha para minimizar: ni pestañas ni selector
        val conRuta = grabando || GrabacionRuta.pendiente || GrabacionRuta.subiendo
        (activity as? MainActivity)?.actualizarBarras()
        btnMinimizar.visibility = if (grabando) View.VISIBLE else View.GONE
        contenido.updatePadding(
            bottom = resources.getDimensionPixelSize(if (grabando) R.dimen.margen else R.dimen.hueco_barra)
        )
        Animaciones.mostrar(layoutEnMarcha, conRuta)
        tvTiempo.visibility = if (conRuta) View.VISIBLE else View.GONE
        // En marcha con el dispositivo: azul conectado, gris mientras se reconecta
        ivConectado.visibility = if (grabando && !conMovil) View.VISIBLE else View.GONE
        ivConectado.imageTintList = ColorStateList.valueOf(
            MaterialColors.getColor(ivConectado, if (conectado) M.attr.colorPrimary else M.attr.colorOnSurfaceVariant)
        )
        ivConectado.contentDescription = if (conectado) "Dispositivo conectado" else "Dispositivo sin conexión"

        // Selector: solo antes de empezar (con la ruta en marcha ya no se puede cambiar)
        Animaciones.mostrar(layoutFuente, !conRuta)
        selectorFuente.check(if (fuenteElegida() == Origen.MOVIL) R.id.btnFuenteMovil else R.id.btnFuenteDispositivo)

        pintarMedida()

        // El pop up ya lo ha visto y ha preferido seguir: queda el aviso, sin estorbar
        val ahorro = AhorroBateria.activo(requireContext())
        if (!ahorro) Ajustes.guardarAhorroAceptado(requireContext(), false) // si vuelve a ponerlo, se pregunta otra vez
        avisoBateria.visibility =
            if (ahorro && !conRuta && Ajustes.ahorroAceptado(requireContext())) View.VISIBLE else View.GONE

        // Un solo botón principal visible: Iniciar (o Conectar, si falta) o Finalizar
        when {
            grabando -> {
                Animaciones.mostrar(btnIniciar, false)
                pintarBotonFinalizar("Finalizar ruta", neutro = true)
                Animaciones.mostrar(btnFinalizar, true)
                tvAyudaIniciar.visibility = View.GONE
            }
            GrabacionRuta.subiendo -> {
                Animaciones.mostrar(btnFinalizar, false)
                Animaciones.mostrar(btnIniciar, true)
                btnIniciar.text = "Iniciar ruta"
                btnIniciar.isEnabled = false
                tvAyudaIniciar.visibility = View.GONE
            }
            GrabacionRuta.pendiente -> {
                Animaciones.mostrar(btnIniciar, false)
                pintarBotonFinalizar("Guardar ruta", neutro = false)
                Animaciones.mostrar(btnFinalizar, true)
                tvAyudaIniciar.visibility = View.GONE
            }
            else -> {
                Animaciones.mostrar(btnFinalizar, false)
                Animaciones.mostrar(btnIniciar, true)
                // El dispositivo elegido y sin conectar: lo primero es conectarlo
                val sinDispositivo = !conMovil && !tieneDispositivos
                val conectar = !conMovil && !conectado
                btnIniciar.text = when {
                    sinDispositivo -> "Necesitas un dispositivo Trackify"
                    conectar -> "Conectar dispositivo"
                    else -> "Iniciar ruta"
                }
                btnIniciar.isEnabled = !sinDispositivo && (!conectar ||
                    (estado != ConexionBle.Estado.BUSCANDO && estado != ConexionBle.Estado.CONECTANDO))
                // Invisible y no quitado: su hueco se queda y nada se mueve al cambiar de opción
                tvAyudaIniciar.visibility = if (sinDispositivo) View.VISIBLE else View.INVISIBLE
            }
        }

        // Punto que late mientras se graba (solo con la pestaña visible)
        val latir = grabando && !enPausa && isResumed && !isHidden
        Animaciones.latido(vPuntoGrabando, latir)

        // Mantener la pantalla encendida mientras se graba (se puede quitar en Ajustes)
        rootView.keepScreenOn = grabando && Ajustes.pantallaEncendida(requireContext())
        callbackAtras.isEnabled = grabando || GrabacionRuta.pendiente || GrabacionRuta.subiendo

        handler.removeCallbacks(relojCronometro)
        relojCronometro.run()
    }

    private fun actualizarCronometro() {
        if (view == null) return
        tvTiempo.text = Formato.duracion(GrabacionRuta.segundos)
        tvTiempoTotal.text = "Total ${Formato.duracion(GrabacionRuta.segundosTotales)}"
        tvTiempoTotal.visibility = if (GrabacionRuta.hayRuta && GrabacionRuta.huboParadas) View.VISIBLE else View.GONE
        val maximos = GrabacionRuta.maximos
        medidor.marcarMaximas(maximos.izquierda, maximos.derecha)
        cifraMaxIzquierda.pintarCifra("Máx. izquierda", Formato.gradosEnteros(maximos.izquierda))
        cifraDistancia.pintarCifra("Distancia", Formato.distancia(GrabacionRuta.distanciaKm()), View.TEXT_ALIGNMENT_CENTER)
        cifraMaxDerecha.pintarCifra("Máx. derecha", Formato.gradosEnteros(maximos.derecha), View.TEXT_ALIGNMENT_VIEW_END)
    }

    // ---------- Bluetooth ----------

    private fun conectarDispositivo() {
        val ctx = context ?: return
        // Sin ningún Trackify vinculado no tiene sentido pedir permisos ni Bluetooth
        if (SessionManager(ctx).obtenerDispositivos().isEmpty()) {
            mostrarMensaje("Aún no tienes ningún Trackify vinculado", "Vincular") {
                (activity as? MainActivity)?.irAPerfil()
            }
            return
        }
        if (!ConexionBle.tienePermisos(ctx)) {
            pedirPermisosLauncher.launch(ConexionBle.permisos)
            return
        }
        val adapter = (ctx.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager).adapter
        if (adapter == null) {
            mostrarMensaje("Este móvil no tiene Bluetooth")
            return
        }
        if (!adapter.isEnabled) {
            activarBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            return
        }
        if (ConexionBle.faltaUbicacionActiva(ctx)) {
            mostrarMensaje("Activa la ubicación del móvil para buscar tu Trackify", "Activar") {
                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
            return
        }
        ConexionBle.conectar()
        if (!GrabacionRuta.grabando) mostrarDialogoConexion()
    }

    /** El pop up que cuenta cómo va la conexión (si ya está abierto, al reintentar, se repinta solo). */
    private fun mostrarDialogoConexion() {
        if (dialogoConexion?.abierto == true) return
        dialogoConexion = DialogoConexion(
            requireContext(),
            alReintentar = { conectarDispositivo() },
            // Cancelar la búsqueda o cerrar el error: la pantalla vuelve a "Falta conectar"
            alCerrar = { ConexionBle.desconectar() }
        ).also { it.mostrar(ConexionBle.estado) }
    }

    // ---------- Grabación de ruta ----------

    private fun iniciarRuta(yaRefrescado: Boolean = false) {
        if (GrabacionRuta.grabando || GrabacionRuta.pendiente || GrabacionRuta.subiendo) return
        val sesion = SessionManager(requireContext())
        if (sesion.obtenerMotos() == null && !ConexionBle.estaConectado) {
            // Nunca se han bajado las motos (instalación nueva): no se sabe si tiene un dispositivo
            if (yaRefrescado) preguntarSinConexion() else refrescarMotos {
                // Si resulta que tiene dispositivo, ahora ya puede elegir: no se empieza por él
                if (SessionManager(requireContext()).obtenerDispositivos().isEmpty()) iniciarRuta(yaRefrescado = true)
                else mostrarMensaje("Elige con qué quieres grabar la ruta")
            }
            return
        }
        val accion = EleccionFuente.alPulsarIniciar(
            elegida = fuenteElegida(),
            dispositivoConectado = ConexionBle.estaConectado
        )
        when (accion) {
            AccionIniciar.GRABAR_DISPOSITIVO -> mirarBateria { pedirNotificacionesYEmpezar(Origen.DISPOSITIVO) }
            AccionIniciar.GRABAR_MOVIL -> mirarBateria { prepararRutaMovil() }
            AccionIniciar.CONECTAR -> conectarDispositivo()
        }
    }

    /** Sin red y sin caché: puede que tenga un dispositivo y no lo sepamos, así que se pregunta. */
    private fun preguntarSinConexion() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Sin conexión")
            .setMessage("No se ha podido comprobar si tienes un dispositivo Trackify. Puedes grabar esta ruta con los sensores del móvil.")
            .setPositiveButton("Grabar con el móvil") { _, _ -> mirarBateria { prepararRutaMovil() } }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    /** De vuelta del ajuste: si lo ha cambiado, la ruta sigue empezando sin volver a pulsar. */
    private fun seguirSinAhorro(quitado: Boolean) {
        val seguir = alQuitarAhorro ?: return
        alQuitarAhorro = null
        if (quitado) seguir()
    }

    /** Con ahorro de batería la ruta se puede cortar: se avisa antes de empezar, hasta que lo quite o lo acepte. */
    private fun mirarBateria(seguir: () -> Unit) {
        val ctx = requireContext()
        alQuitarAhorro = null // ha vuelto a pulsar Iniciar: manda esta vez
        if (!AhorroBateria.activo(ctx) || Ajustes.ahorroAceptado(ctx)) {
            seguir()
            return
        }
        AhorroBateria.preguntar(
            ctx,
            alCambiar = {
                alQuitarAhorro = seguir
                AhorroBateria.abrirAjuste(requireActivity())
            },
            alSeguir = {
                Ajustes.guardarAhorroAceptado(ctx, true)
                actualizarPantalla()
                seguir()
            }
        )
    }

    /** Permiso de ubicación y ubicación del sistema encendida antes de grabar con el móvil. */
    private fun prepararRutaMovil() {
        val ctx = requireContext()
        if (!SensoresMovil.tienePermisos(ctx)) {
            pedirUbicacionLauncher.launch(SensoresMovil.permisos)
            return
        }
        if (SensoresMovil.ubicacionApagada(ctx)) {
            mostrarMensaje("Activa la ubicación del móvil para grabar la ruta", "Activar") {
                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
            return
        }
        pedirNotificacionesYEmpezar(Origen.MOVIL)
    }

    private fun pedirNotificacionesYEmpezar(origen: Origen) {
        origenPorEmpezar = origen
        val ctx = requireContext()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pedirNotificacionesLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            buscarUbicacion(origen)
        }
    }

    /** La ruta empieza cuando el GPS tiene señal, o antes si el usuario no quiere esperar. */
    private fun buscarUbicacion(origen: Origen) {
        busquedaUbicacion?.cancelar()
        busquedaUbicacion = BusquedaUbicacion(
            requireContext(),
            fuente = if (origen == Origen.MOVIL) SensoresMovil else ConexionBle,
            appDelante = { isResumed },
            alEmpezar = { comenzarRuta(origen) },
            alActivar = { startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) },
            alReintentar = { iniciarRuta() }
        ).also { it.empezar() }
    }

    private fun comenzarRuta(origen: Origen) {
        if (GrabacionRuta.grabando || (origen == Origen.DISPOSITIVO && !ConexionBle.estaConectado)) {
            actualizarPantalla()
            return
        }
        tvTiempo.text = Formato.duracion(0L)
        // Con el móvil, el dispositivo no hace falta durante la ruta
        if (origen == Origen.MOVIL) ConexionBle.desconectar()
        GrabacionRuta.iniciar(origen)
        if (origen == Origen.MOVIL) {
            mostrarMensaje(
                if (SensoresMovil.tieneGiroscopio) "Para más precisión, sujeta el móvil al manillar"
                else "Este móvil no tiene giróscopo: la ruta se graba sin inclinación"
            )
        }
    }

    /** Para el tiempo y abre Guardar ruta; desde ahí se puede seguir grabando. */
    private fun finalizarRuta() {
        GrabacionRuta.pausar()
        guardarRutaLauncher.launch(Intent(requireContext(), GuardarRutaActivity::class.java))
    }

    private fun alVolverDeGuardar(datos: Intent?) {
        val mensaje = datos?.getStringExtra(GuardarRutaActivity.EXTRA_MENSAJE) ?: return
        @Suppress("DEPRECATION")
        val ruta = datos.getSerializableExtra(GuardarRutaActivity.EXTRA_RUTA) as? RutaResponse
        if (ruta == null) mostrarMensaje(mensaje) else mostrarMensaje(mensaje, accion = "Ver ruta") {
            startActivity(Intent(requireContext(), RutaDetalleActivity::class.java).putExtra(RutaDetalleActivity.EXTRA_RUTA, ruta))
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(relojCronometro)
        super.onDestroy()
    }
}

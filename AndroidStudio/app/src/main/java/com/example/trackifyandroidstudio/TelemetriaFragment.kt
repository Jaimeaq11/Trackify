package com.example.trackifyandroidstudio

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pantalla de telemetría: solo muestra y manda órdenes.
 * Los datos vienen de la fuente de la ruta (ConexionBle o SensoresMovil) y la ruta vive en
 * GrabacionRuta, así que cerrar esta pantalla (o la app) no corta la grabación.
 * Qué fuente se usa lo decide EleccionFuente al pulsar Iniciar.
 */
class TelemetriaFragment : Fragment(R.layout.fragment_telemetria), ConexionBle.Observador {

    private lateinit var rootView: View
    private lateinit var topAppBar: MaterialToolbar
    private lateinit var ivEstadoDispositivo: ImageView
    private lateinit var tvEstado: TextView
    private lateinit var tvTituloFuente: TextView
    private lateinit var tvAvisoParada: TextView
    private lateinit var tvInclinacion: TextView
    private lateinit var tvLadoInclinacion: TextView
    private lateinit var tvAvisoVelocidad: TextView
    private lateinit var medidor: MedidorInclinacion
    private lateinit var tvVelocidad: TextView
    private lateinit var tvTiempo: TextView
    private lateinit var tvAyudaIniciar: TextView
    private lateinit var selectorFuente: MaterialButtonToggleGroup
    private lateinit var btnFuenteDispositivo: MaterialButton
    private lateinit var btnIniciar: MaterialButton
    private lateinit var btnFinalizar: MaterialButton
    private lateinit var vPuntoGrabando: View

    private val handler = Handler(Looper.getMainLooper())
    /** Pidiendo las motos para el diálogo de guardar: que otro toque no abra otro diálogo. */
    private var preparandoGuardar = false
    /** Con qué se va a empezar la ruta mientras se piden permisos. */
    private var origenPorEmpezar = Origen.DISPOSITIVO

    private val formatoSoloFecha = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    private val formatoSoloHora = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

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
    ) { comenzarRuta(origenPorEmpezar) }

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

    // Primera moto antes de la primera ruta: al volver del formulario se intenta iniciar otra vez
    private val añadirMotoLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK) refrescarMotos { iniciarRuta() }
    }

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
            activity?.moveTaskToBack(true)
            if (GrabacionRuta.grabando) mostrarMensaje("La ruta se sigue grabando")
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
        topAppBar = view.findViewById(R.id.topAppBar)
        ivEstadoDispositivo = view.findViewById(R.id.ivEstadoDispositivo)
        tvEstado = view.findViewById(R.id.tvEstado)
        tvTituloFuente = view.findViewById(R.id.tvTituloFuente)
        tvAvisoParada = view.findViewById(R.id.tvAvisoParada)
        tvInclinacion = view.findViewById(R.id.tvInclinacion)
        tvLadoInclinacion = view.findViewById(R.id.tvLadoInclinacion)
        tvAvisoVelocidad = view.findViewById(R.id.tvAvisoVelocidad)
        medidor = view.findViewById(R.id.medidorInclinacion)
        // El número sigue a la aguja (suavizada), no al dato en bruto: así se lee sin marear
        medidor.alMoverse = { grados -> mostrarInclinacion(grados) }
        tvVelocidad = view.findViewById(R.id.tvVelocidad)
        tvTiempo = view.findViewById(R.id.tvTiempo)
        tvAyudaIniciar = view.findViewById(R.id.tvAyudaIniciar)
        selectorFuente = view.findViewById(R.id.selectorFuente)
        btnFuenteDispositivo = view.findViewById(R.id.btnFuenteDispositivo)
        btnIniciar = view.findViewById(R.id.btnIniciar)
        btnFinalizar = view.findViewById(R.id.btnFinalizar)
        vPuntoGrabando = view.findViewById(R.id.vPuntoGrabando)

        actualizarNombrePiloto()

        selectorFuente.addOnButtonCheckedListener { _, boton, marcado ->
            if (marcado) elegirFuente(if (boton == R.id.btnFuenteMovil) Origen.MOVIL else Origen.DISPOSITIVO)
        }
        btnIniciar.setOnClickListener { iniciarRuta() }
        btnFinalizar.setOnClickListener { mostrarDialogoGuardarRuta() }
        tvAyudaIniciar.setOnClickListener {
            // "¿Tienes un dispositivo Trackify? Vincúlalo": lleva a Mis motos
            if (SessionManager(requireContext()).obtenerDispositivos().isEmpty() && !GrabacionRuta.grabando) {
                startActivity(Intent(requireContext(), MotosActivity::class.java))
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
            mostrarMensaje("Se ha recuperado una ruta sin guardar. Pulsa Finalizar ruta para guardarla o descartarla.")
        }
    }

    override fun onPause() {
        super.onPause()
        Animaciones.latido(vPuntoGrabando, false) // nada animándose con la app en segundo plano
    }

    override fun onResume() {
        super.onResume()
        actualizarPantalla()
    }

    override fun onDestroyView() {
        Animaciones.latido(vPuntoGrabando, false)
        handler.removeCallbacks(relojCronometro)
        ConexionBle.quitarObservador(this)
        SensoresMovil.quitarObservador(observadorMovil)
        GrabacionRuta.alCambiar = null
        super.onDestroyView()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        // Al volver a esta pestaña (p. ej. tras editar el perfil) se refresca el nombre
        if (!hidden && isAdded) actualizarNombrePiloto()
        if (isAdded && view != null) {
            if (hidden) Animaciones.latido(vPuntoGrabando, false) else actualizarPantalla()
        }
    }

    private fun actualizarNombrePiloto() {
        val nombre = SessionManager(requireContext()).obtenerNombre()
        topAppBar.subtitle = nombre.ifBlank { null }
    }

    // ---------- Datos que llegan de ConexionBle ----------

    override fun onEstado(estado: ConexionBle.Estado) {
        if (view != null) actualizarPantalla()
    }

    override fun onTelemetria(telemetria: Telemetria) {
        // Con el móvil elegido (o grabando con él) no se mezclan datos del dispositivo
        if (fuenteActual() == Origen.DISPOSITIVO) mostrarTelemetria(telemetria)
    }

    /** Cuándo se escribió por última vez el número (con el móvil llegan ~50 datos por segundo). */
    private var ultimoTextoMs = 0L
    private val INTERVALO_TEXTO_MS = 40L // por debajo de los 50 ms del ESP32: pasan todas sus tramas aunque lleguen con algo de vaivén

    private fun mostrarTelemetria(telemetria: Telemetria) {
        if (view == null) return
        // La aguja recibe todos los datos y el número la sigue (alMoverse); la velocidad, como mucho cada 40 ms
        medidor.objetivo = telemetria.inclinacion
        val ahora = android.os.SystemClock.elapsedRealtime()
        if (ahora - ultimoTextoMs < INTERVALO_TEXTO_MS) return
        ultimoTextoMs = ahora
        tvVelocidad.text = Formato.velocidad(telemetria.velocidad)
        actualizarAvisoVelocidad(telemetria.velocidad)
    }

    /**
     * Con el móvil la tumbada sale de velocidad × giro, así que por debajo de ~10 km/h vale 0:
     * se avisa para que no parezca que no funciona. Mientras se graba con el móvil el hueco se
     * reserva (INVISIBLE) para que la tarjeta no cambie de alto al cruzar los 10 km/h ni al perder
     * el GPS (entonces ya lo dice "Esperando señal GPS…").
     */
    private fun actualizarAvisoVelocidad(velocidadKmh: Double = 0.0) {
        val conMovil = GrabacionRuta.grabando && GrabacionRuta.origen == Origen.MOVIL
        val lenta = velocidadKmh < CalculoTumbada.VELOCIDAD_MIN_MS * 3.6
        tvAvisoVelocidad.visibility = when {
            !conMovil -> View.GONE
            !SensoresMovil.lista -> View.INVISIBLE
            lenta -> View.VISIBLE
            else -> View.INVISIBLE
        }
    }

    /** Grados enteros (con signo) que se ven ahora en el número. */
    private var gradosMostrados = 0

    /**
     * Número en grados enteros (sin signo, con el color de la tumbada) y lado de la curva, con lo
     * que marca la aguja. Solo se reescribe cuando cambia el grado entero.
     */
    private fun mostrarInclinacion(grados: Double) {
        val entero = Formato.gradosEnDirecto(grados, gradosMostrados)
        if (entero == gradosMostrados && tvInclinacion.tag != null) return
        gradosMostrados = entero
        tvInclinacion.tag = entero
        val magnitud = kotlin.math.abs(entero)
        val lado = when {
            magnitud < 2 -> "Recto"
            entero > 0 -> "Derecha"
            else -> "Izquierda"
        }
        tvInclinacion.text = "$magnitud°"
        tvInclinacion.setTextColor(ColorTumbada.argb(entero.toDouble(), Ajustes.temaOscuro(requireContext())))
        tvLadoInclinacion.text = lado.uppercase()
        tvInclinacion.contentDescription = if (magnitud < 2) "Inclinación: recto" else
            "Inclinación: $magnitud grados a la ${lado.lowercase()}"
    }

    // ---------- Selector Móvil / Dispositivo ----------

    /** Lo marcado en el selector. */
    private fun fuenteElegida(): Origen = EleccionFuente.elegida(
        Ajustes.origenElegido(requireContext()),
        SessionManager(requireContext()).obtenerDispositivos().isNotEmpty()
    )

    /** La de la ruta en curso o, si no hay ninguna, la elegida para la siguiente. */
    private fun fuenteActual(): Origen = GrabacionRuta.origen ?: fuenteElegida()

    private fun elegirFuente(origen: Origen) {
        // También salta al pintar el selector desde código: ahí no hay nada que cambiar
        if (origen == fuenteElegida()) return
        Ajustes.guardarOrigenElegido(requireContext(), origen)
        // Si estaba buscando el dispositivo, se deja; si ya está conectado, sigue por si vuelve a él
        if (origen == Origen.MOVIL && !ConexionBle.estaConectado) ConexionBle.desconectar()
        medidor.objetivo = 0.0
        tvVelocidad.text = Formato.velocidad(0.0)
        actualizarPantalla()
    }

    /** Refresca en local las motos de la cuenta (para saber si hay que pedir una antes de grabar). */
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
        val snackbar = Snackbar.make(rootView, texto, duracion)
        if (accion != null && onAccion != null) snackbar.setAction(accion) { onAccion() }
        snackbar.show()
    }

    private fun mostrarEstadoDispositivo(texto: String, @ColorRes color: Int) {
        val ctx = context ?: return
        tvEstado.text = texto
        tvEstado.setTextColor(ContextCompat.getColor(ctx, color))
        val colorIcono = if (ConexionBle.estaConectado) R.color.md_theme_secondary else R.color.md_theme_onSurfaceVariant
        ivEstadoDispositivo.imageTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, colorIcono))
    }

    /** Repinta todo a partir del estado de la conexión y de la ruta. */
    private fun actualizarPantalla() {
        if (!isAdded || view == null) return
        val estado = ConexionBle.estado
        val conectado = ConexionBle.estaConectado
        val grabando = GrabacionRuta.grabando
        val conMovil = fuenteActual() == Origen.MOVIL
        val tieneDispositivos = SessionManager(requireContext()).obtenerDispositivos().isNotEmpty()

        // Tarjeta de arriba: estado de la fuente de la ruta en curso o de la elegida
        tvTituloFuente.text = if (conMovil) "MÓVIL" else "DISPOSITIVO TRACKIFY"
        ivEstadoDispositivo.setImageResource(if (conMovil) R.drawable.ic_smartphone else R.drawable.ic_chip)
        // En una parada manda el aviso de la pausa, salvo que haya algo apagado que el usuario tenga que activar
        val enPausa = GrabacionRuta.enParada && GrabacionRuta.fuente?.apagada == false
        tvAvisoParada.visibility = if (enPausa) View.VISIBLE else View.GONE
        if (enPausa) {
            mostrarEstadoDispositivo("Ruta en pausa: estás parado. Seguirá sola al arrancar.", R.color.md_theme_primary)
            tvAvisoParada.text = avisoEnParada(GrabacionRuta.origen)
        } else if (conMovil) {
            val movil = SensoresMovil
            when {
                grabando && movil.lista -> mostrarEstadoDispositivo("Grabando ruta…", R.color.md_theme_primary)
                movil.esError -> mostrarEstadoDispositivo(movil.textoEstado, R.color.md_theme_error)
                else -> mostrarEstadoDispositivo(movil.textoEstado, R.color.md_theme_onSurface)
            }
        } else when {
            grabando && conectado -> mostrarEstadoDispositivo("Grabando ruta…", R.color.md_theme_primary)
            conectado -> mostrarEstadoDispositivo(estado.texto, R.color.md_theme_secondary)
            estado.esError -> mostrarEstadoDispositivo(estado.texto, R.color.md_theme_error)
            else -> mostrarEstadoDispositivo(estado.texto, R.color.md_theme_onSurface)
        }

        // Selector: solo antes de empezar (con la ruta en marcha ya no se puede cambiar)
        Animaciones.mostrar(selectorFuente, !grabando && !GrabacionRuta.pendiente && !GrabacionRuta.subiendo)
        btnFuenteDispositivo.isEnabled = tieneDispositivos
        selectorFuente.check(if (fuenteElegida() == Origen.MOVIL) R.id.btnFuenteMovil else R.id.btnFuenteDispositivo)

        // El aviso de los 10 km/h lo refresca cada dato del móvil; sin ruta con el móvil, fuera
        if (!(grabando && conMovil)) tvAvisoVelocidad.visibility = View.GONE

        // Un solo botón principal visible: Iniciar (o Conectar, si falta) o Finalizar
        when {
            grabando -> {
                Animaciones.mostrar(btnIniciar, false)
                Animaciones.mostrar(btnFinalizar, true)
                Animaciones.mostrar(tvAyudaIniciar, false)
            }
            GrabacionRuta.subiendo -> {
                Animaciones.mostrar(btnFinalizar, false)
                Animaciones.mostrar(btnIniciar, true)
                pintarBotonIniciar(conectar = false)
                btnIniciar.isEnabled = false
                tvAyudaIniciar.text = "Guardando la ruta…"
                Animaciones.mostrar(tvAyudaIniciar, true)
            }
            GrabacionRuta.pendiente -> {
                Animaciones.mostrar(btnIniciar, false)
                Animaciones.mostrar(btnFinalizar, true)
                tvAyudaIniciar.text = "La ruta sigue en el móvil. Pulsa Finalizar ruta para guardarla o descartarla."
                Animaciones.mostrar(tvAyudaIniciar, true)
            }
            else -> {
                Animaciones.mostrar(btnFinalizar, false)
                Animaciones.mostrar(btnIniciar, true)
                // El dispositivo elegido y sin conectar: lo primero es conectarlo
                val conectar = !conMovil && !conectado
                pintarBotonIniciar(conectar)
                btnIniciar.isEnabled = !conectar ||
                    (estado != ConexionBle.Estado.BUSCANDO && estado != ConexionBle.Estado.CONECTANDO)
                tvAyudaIniciar.text = "¿Tienes un dispositivo Trackify? Vincúlalo en Perfil › Mis motos"
                Animaciones.mostrar(tvAyudaIniciar, !tieneDispositivos)
            }
        }

        // Punto que late mientras se graba (solo con la pestaña visible)
        val latir = grabando && !enPausa && isResumed && !isHidden
        vPuntoGrabando.visibility = if (grabando) View.VISIBLE else View.GONE
        Animaciones.latido(vPuntoGrabando, latir)

        // Mantener la pantalla encendida mientras se graba (se puede quitar en Ajustes)
        rootView.keepScreenOn = grabando && Ajustes.pantallaEncendida(requireContext())
        callbackAtras.isEnabled = grabando || GrabacionRuta.pendiente || GrabacionRuta.subiendo

        handler.removeCallbacks(relojCronometro)
        relojCronometro.run()
    }

    private fun pintarBotonIniciar(conectar: Boolean) {
        btnIniciar.text = if (conectar) "Conectar dispositivo" else "Iniciar ruta"
        btnIniciar.setIconResource(if (conectar) R.drawable.ic_bluetooth else R.drawable.ic_play)
    }

    private fun actualizarCronometro() {
        if (view == null) return
        tvTiempo.text = Formato.duracion(GrabacionRuta.segundos)
    }

    // ---------- Bluetooth ----------

    private fun conectarDispositivo() {
        val ctx = context ?: return
        // Sin ningún Trackify vinculado no tiene sentido pedir permisos ni Bluetooth
        if (SessionManager(ctx).obtenerDispositivos().isEmpty()) {
            mostrarMensaje("Aún no tienes ningún Trackify vinculado", "Vincular") {
                startActivity(Intent(ctx, MotosActivity::class.java))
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
            dispositivoConectado = ConexionBle.estaConectado,
            motosEnCache = sesion.obtenerMotos()?.size
        )
        when (accion) {
            AccionIniciar.GRABAR_DISPOSITIVO -> pedirNotificacionesYEmpezar(Origen.DISPOSITIVO)
            AccionIniciar.GRABAR_MOVIL -> prepararRutaMovil()
            AccionIniciar.CONECTAR -> conectarDispositivo()
            AccionIniciar.PEDIR_MOTO -> pedirPrimeraMoto()
        }
    }

    /** Sin red y sin caché: puede que tenga un dispositivo y no lo sepamos, así que se pregunta. */
    private fun preguntarSinConexion() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Sin conexión")
            .setMessage("No se ha podido comprobar si tienes un dispositivo Trackify. Puedes grabar esta ruta con los sensores del móvil.")
            .setPositiveButton("Grabar con el móvil") { _, _ -> prepararRutaMovil() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun pedirPrimeraMoto() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Añade tu moto")
            .setMessage("Antes de tu primera ruta, dinos qué moto llevas.")
            .setPositiveButton("Añadir moto") { _, _ ->
                añadirMotoLauncher.launch(Intent(requireContext(), MotoFormActivity::class.java))
            }
            .setNegativeButton("Ahora no", null)
            .show()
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
            comenzarRuta(origen)
        }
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

    private fun mostrarDialogoGuardarRuta() {
        if (preparandoGuardar) return
        // El tiempo se para mientras se decide; "Seguir grabando" continúa desde aquí
        GrabacionRuta.pausar()
        if (GrabacionRuta.origen != Origen.MOVIL) {
            // Con el dispositivo, la moto sale de su serie en el servidor
            construirDialogoGuardar(null)
            return
        }
        // Con el móvil hace falta la lista de motos (nombres) para el campo Moto
        preparandoGuardar = true
        btnFinalizar.isEnabled = false
        mostrarMensaje("Preparando la ruta…")
        val token = SessionManager(requireContext()).obtenerToken() ?: ""
        RetrofitClient.api.obtenerMotos("Bearer $token").enqueue(object : Callback<List<MotoResponse>> {
            override fun onResponse(call: Call<List<MotoResponse>>, response: Response<List<MotoResponse>>) {
                preparandoGuardar = false
                if (!isAdded) return
                btnFinalizar.isEnabled = true
                val motos = response.body()?.takeIf { response.isSuccessful }
                motos?.let { SessionManager(requireContext()).guardarMotos(it.map { m -> m.id }) }
                if (motos == null) sinListaDeMotos() else construirDialogoGuardar(motos)
            }

            override fun onFailure(call: Call<List<MotoResponse>>, t: Throwable) {
                preparandoGuardar = false
                if (!isAdded) return
                btnFinalizar.isEnabled = true
                sinListaDeMotos()
            }
        })
    }

    /**
     * Ruta con el móvil y sin la lista de motos del servidor (sin red). Con una sola moto en la caché
     * se sabe cuál es y se sigue; con varias (o sin caché) no se puede elegir, así que no se guarda
     * a ciegas: sin red la subida tampoco saldría. La ruta sigue pausada y en disco.
     */
    private fun sinListaDeMotos() {
        if (SessionManager(requireContext()).obtenerMotos()?.size == 1) {
            construirDialogoGuardar(null)
            return
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Sin conexión")
            .setMessage("Hace falta conexión para elegir la moto y guardar la ruta. La ruta no se pierde: sigue en el móvil.")
            .setCancelable(false)
            .setPositiveButton("Reintentar") { _, _ -> mostrarDialogoGuardarRuta() }
            .setNegativeButton("Seguir grabando") { _, _ -> GrabacionRuta.reanudar() }
            .setNeutralButton("Descartar") { _, _ -> confirmarDescartarRuta() }
            .show()
            .marcarPrincipal()
            .marcarDestructivo(DialogInterface.BUTTON_NEUTRAL)
    }

    /** [motos] = lista del servidor (con nombres) o null si no se pudo pedir (se usa la caché, sin campo). */
    private fun construirDialogoGuardar(motos: List<MotoResponse>?) {
        val sesion = SessionManager(requireContext())
        val conMovil = GrabacionRuta.origen == Origen.MOVIL
        val decision = if (conMovil) {
            EleccionFuente.motoAlGuardar(motos?.map { it.id } ?: sesion.obtenerMotos().orEmpty(), sesion.obtenerUltimaMotoMovil())
        } else {
            MotoAlGuardar.Ninguna
        }
        var motoElegida: Long? = when (decision) {
            is MotoAlGuardar.Directa -> decision.id
            is MotoAlGuardar.Elegir -> decision.preseleccion
            MotoAlGuardar.Ninguna -> null
        }

        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((24 * dp).toInt(), (12 * dp).toInt(), (24 * dp).toInt(), (4 * dp).toInt())
        }

        val tilNombre = TextInputLayout(ctx).apply {
            hint = "Nombre de la ruta"
            placeholderText = "Ej. Curvas de Aracena"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            setBoxCornerRadii(12 * dp, 12 * dp, 12 * dp, 12 * dp)
        }
        val etNombre = TextInputEditText(tilNombre.context).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        }
        tilNombre.addView(etNombre)

        val tilDescripcion = TextInputLayout(ctx).apply {
            hint = "Descripción (opcional)"
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            setBoxCornerRadii(12 * dp, 12 * dp, 12 * dp, 12 * dp)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (12 * dp).toInt() }
        }
        val etDescripcion = TextInputEditText(tilDescripcion.context).apply {
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        tilDescripcion.addView(etDescripcion)

        container.addView(tilNombre)
        // Varias motos y lista con nombres: campo Moto con la última usada con el móvil ya elegida
        if (decision is MotoAlGuardar.Elegir && motos != null) {
            container.addView(crearCampoMoto(ctx, motos, decision.preseleccion) { motoElegida = it })
        }
        container.addView(tilDescripcion)

        val total = Formato.totalConParadas(GrabacionRuta.segundos, GrabacionRuta.segundosTotales)
        val resumen = listOfNotNull(
            "${if (total == null) "Duración" else "En marcha"} ${Formato.duracion(GrabacionRuta.segundos)}",
            total,
            Formato.distancia(GrabacionRuta.distanciaKm())
        ).joinToString(" · ")

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Guardar ruta")
            .setMessage(resumen)
            .setView(container)
            .setCancelable(false)
            .setPositiveButton("Guardar") { _, _ ->
                cerrarTeclado(etNombre)
                val nombreFinal = etNombre.text?.toString()?.trim().orEmpty()
                    .ifEmpty { "Ruta del ${Formato.fecha(formatoSoloFecha.format(Date()))}" }
                val descFinal = etDescripcion.text?.toString()?.trim().orEmpty()
                finalizarYEnviarRuta(nombreFinal, descFinal, motoElegida)
            }
            .setNegativeButton("Seguir grabando") { _, _ ->
                cerrarTeclado(etNombre)
                GrabacionRuta.reanudar()
            }
            .setNeutralButton("Descartar") { _, _ ->
                cerrarTeclado(etNombre)
                confirmarDescartarRuta()
            }
            .show()
            .marcarPrincipal()
            .marcarDestructivo(DialogInterface.BUTTON_NEUTRAL)
    }

    private fun confirmarDescartarRuta() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("¿Descartar la ruta?")
            .setMessage("Se perderán los datos grabados en esta salida. Esta acción no se puede deshacer.")
            .setCancelable(false)
            .setPositiveButton("Descartar") { _, _ ->
                GrabacionRuta.terminar()
                mostrarMensaje("Ruta descartada")
            }
            .setNegativeButton("Volver") { _, _ ->
                mostrarDialogoGuardarRuta()
            }
            .show()
            .marcarDestructivo()
    }

    private fun cerrarTeclado(view: View) {
        val imm = context?.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    /** Desplegable de Material 3 con las motos de la cuenta. */
    private fun crearCampoMoto(
        ctx: Context,
        motos: List<MotoResponse>,
        preseleccion: Long,
        alElegir: (Long) -> Unit
    ): View {
        val dp = resources.displayMetrics.density
        val estilo = ContextThemeWrapper(ctx, com.google.android.material.R.style.Widget_Material3_TextInputLayout_OutlinedBox_ExposedDropdownMenu)
        val tilMoto = TextInputLayout(estilo).apply {
            hint = "Moto"
            endIconMode = TextInputLayout.END_ICON_DROPDOWN_MENU
            setBoxCornerRadii(12 * dp, 12 * dp, 12 * dp, 12 * dp)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (12 * dp).toInt() }
        }
        val nombres = motos.map { it.nombre.ifBlank { "${it.marca} ${it.modelo}" } }
        val campo = MaterialAutoCompleteTextView(tilMoto.context).apply {
            inputType = android.text.InputType.TYPE_NULL
            setSimpleItems(nombres.toTypedArray())
            setText(nombres[motos.indexOfFirst { it.id == preseleccion }.coerceAtLeast(0)], false)
            setOnItemClickListener { _, _, posicion, _ -> alElegir(motos[posicion].id) }
        }
        tilMoto.addView(campo)
        return tilMoto
    }

    private fun finalizarYEnviarRuta(nombreRuta: String, descripcionRuta: String, motoId: Long?) {
        GrabacionRuta.subiendo = true

        val ahora = Date()
        val puntos = GrabacionRuta.listaPuntos
        val nuevaRuta = NuevaRutaRequest(
            nombre = nombreRuta,
            descripcion = descripcionRuta,
            fecha = formatoSoloFecha.format(ahora),
            horaInicio = GrabacionRuta.horaInicio.ifEmpty { formatoSoloHora.format(ahora) },
            horaFin = formatoSoloHora.format(ahora),
            distanciaKm = GrabacionRuta.calcularDistanciaKm(puntos),
            duracionSegundos = GrabacionRuta.segundos,
            duracionTotalSegundos = GrabacionRuta.segundosTotales,
            velocidadMaxima = puntos.maxOfOrNull { it.velocidad } ?: 0.0,
            // Que la máxima nunca salga menor que la de un lado (los lados ven todos los datos)
            inclinacionMaxima = maxOf(
                puntos.maxOfOrNull { it.inclinacion } ?: 0.0,
                GrabacionRuta.maximos.izquierda,
                GrabacionRuta.maximos.derecha
            ),
            inclinacionMaxIzquierda = GrabacionRuta.maximos.izquierda,
            inclinacionMaxDerecha = GrabacionRuta.maximos.derecha,
            origen = (GrabacionRuta.origen ?: Origen.DISPOSITIVO).name,
            puntos = puntos,
            // El servidor asocia la ruta a la moto que lleva este dispositivo
            dispositivoSerie = serieDeLaRuta(GrabacionRuta.origen, GrabacionRuta.serie, ConexionBle.serieConectada),
            motoId = if (GrabacionRuta.origen == Origen.MOVIL) motoId else null
        )

        val token = SessionManager(requireContext()).obtenerToken() ?: ""

        RetrofitClient.api.guardarRuta("Bearer $token", nuevaRuta).enqueue(object : Callback<Long> {
            override fun onResponse(call: Call<Long>, response: Response<Long>) {
                GrabacionRuta.subiendo = false
                val idRuta = response.body()
                if (response.isSuccessful) {
                    if (nuevaRuta.origen == Origen.MOVIL.name && motoId != null) {
                        context?.let { SessionManager(it).guardarUltimaMotoMovil(motoId) }
                    }
                    // La ruta ya está en el servidor: se borra del móvil aunque esta pantalla ya no exista
                    GrabacionRuta.terminar()
                    if (idRuta != null) {
                        mostrarMensaje("Ruta «$nombreRuta» guardada", accion = "Añadir fotos") {
                            abrirRutaGuardada(nuevaRuta, idRuta)
                        }
                    } else {
                        mostrarMensaje("Ruta «$nombreRuta» guardada")
                    }
                } else {
                    errorAlGuardar(nombreRuta, descripcionRuta, motoId)
                }
            }

            override fun onFailure(call: Call<Long>, t: Throwable) {
                GrabacionRuta.subiendo = false
                errorAlGuardar(nombreRuta, descripcionRuta, motoId)
            }
        })
    }

    /** Abre el detalle de la ruta recién guardada (ahí se le añaden las fotos). */
    private fun abrirRutaGuardada(ruta: NuevaRutaRequest, id: Long) {
        val ctx = context ?: return
        val resumen = RutaResponse(
            id = id,
            nombre = ruta.nombre,
            descripcion = ruta.descripcion,
            fecha = ruta.fecha,
            horaInicio = ruta.horaInicio,
            horaFin = ruta.horaFin,
            distanciaKm = ruta.distanciaKm,
            duracionSegundos = ruta.duracionSegundos,
            duracionTotalSegundos = ruta.duracionTotalSegundos,
            velocidadMaxima = ruta.velocidadMaxima,
            inclinacionMaxima = ruta.inclinacionMaxima,
            inclinacionMaxIzquierda = ruta.inclinacionMaxIzquierda,
            inclinacionMaxDerecha = ruta.inclinacionMaxDerecha,
            origen = ruta.origen,
            motoId = ruta.motoId
        )
        startActivity(Intent(ctx, RutaDetalleActivity::class.java).putExtra(RutaDetalleActivity.EXTRA_RUTA, resumen))
    }

    /** Si falla la subida, la ruta no se pierde: sigue en el móvil (también en disco) y se puede reintentar. */
    private fun errorAlGuardar(nombreRuta: String, descripcionRuta: String, motoId: Long?) {
        actualizarPantalla()
        mostrarMensaje(
            "No se pudo guardar la ruta. Revisa tu conexión.",
            accion = "Reintentar",
            duracion = Snackbar.LENGTH_INDEFINITE
        ) {
            finalizarYEnviarRuta(nombreRuta, descripcionRuta, motoId)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(relojCronometro)
        super.onDestroy()
    }
}

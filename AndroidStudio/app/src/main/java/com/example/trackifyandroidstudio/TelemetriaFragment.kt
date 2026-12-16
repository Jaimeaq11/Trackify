package com.example.trackifyandroidstudio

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
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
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
 * La conexión con el ESP32 vive en ConexionBle y la ruta en GrabacionRuta, así que
 * cerrar esta pantalla (o la app) no corta la grabación.
 */
class TelemetriaFragment : Fragment(R.layout.fragment_telemetria), ConexionBle.Observador {

    private lateinit var rootView: View
    private lateinit var topAppBar: MaterialToolbar
    private lateinit var ivEstadoDispositivo: ImageView
    private lateinit var tvEstado: TextView
    private lateinit var tvInclinacion: TextView
    private lateinit var tvVelocidad: TextView
    private lateinit var tvTiempo: TextView
    private lateinit var tvAyudaIniciar: TextView
    private lateinit var btnConectarBle: MaterialButton
    private lateinit var btnIniciar: MaterialButton
    private lateinit var btnFinalizar: MaterialButton
    private lateinit var vPuntoGrabando: View

    private val handler = Handler(Looper.getMainLooper())
    private var subiendoRuta = false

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
    ) { comenzarRuta() }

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
        tvInclinacion = view.findViewById(R.id.tvInclinacion)
        tvVelocidad = view.findViewById(R.id.tvVelocidad)
        tvTiempo = view.findViewById(R.id.tvTiempo)
        tvAyudaIniciar = view.findViewById(R.id.tvAyudaIniciar)
        btnConectarBle = view.findViewById(R.id.btnConectarBle)
        btnIniciar = view.findViewById(R.id.btnIniciar)
        btnFinalizar = view.findViewById(R.id.btnFinalizar)
        vPuntoGrabando = view.findViewById(R.id.vPuntoGrabando)

        actualizarNombrePiloto()

        btnConectarBle.setOnClickListener { conectarDispositivo() }
        btnIniciar.setOnClickListener { iniciarRuta() }
        btnFinalizar.setOnClickListener { mostrarDialogoGuardarRuta() }

        // Atrás con una ruta en curso: la app pasa a segundo plano (como el botón de inicio)
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, callbackAtras)

        GrabacionRuta.inicializar(requireContext())
        GrabacionRuta.alCambiar = { actualizarPantalla() }
        ConexionBle.añadirObservador(this)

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
        if (view == null) return
        tvInclinacion.text = Formato.inclinacion(kotlin.math.abs(telemetria.inclinacion))
        tvVelocidad.text = Formato.velocidad(telemetria.velocidad)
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

        when {
            grabando && conectado -> mostrarEstadoDispositivo("Grabando ruta…", R.color.md_theme_primary)
            conectado -> mostrarEstadoDispositivo(estado.texto, R.color.md_theme_secondary)
            estado.esError -> mostrarEstadoDispositivo(estado.texto, R.color.md_theme_error)
            else -> mostrarEstadoDispositivo(estado.texto, R.color.md_theme_onSurface)
        }

        // Durante una ruta la reconexión es automática: no hace falta el botón
        Animaciones.mostrar(btnConectarBle, !(conectado || grabando))
        btnConectarBle.isEnabled = !ConexionBle.estaOcupado

        // Un solo botón principal visible: Iniciar (deshabilitado sin dispositivo) o Finalizar
        when {
            grabando -> {
                Animaciones.mostrar(btnIniciar, false)
                Animaciones.mostrar(btnFinalizar, true)
                Animaciones.mostrar(tvAyudaIniciar, false)
            }
            subiendoRuta -> {
                Animaciones.mostrar(btnFinalizar, false)
                Animaciones.mostrar(btnIniciar, true)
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
                btnIniciar.isEnabled = conectado
                tvAyudaIniciar.text = if (SessionManager(requireContext()).obtenerDispositivos().isEmpty()) {
                    "Vincula tu dispositivo Trackify en Perfil › Mis motos para empezar"
                } else {
                    "Conecta el dispositivo para empezar una ruta"
                }
                Animaciones.mostrar(tvAyudaIniciar, !conectado)
            }
        }

        // Punto que late mientras se graba (solo con la pestaña visible)
        val latir = grabando && isResumed && !isHidden
        vPuntoGrabando.visibility = if (grabando) View.VISIBLE else View.GONE
        Animaciones.latido(vPuntoGrabando, latir)

        // Mantener la pantalla encendida mientras se graba
        rootView.keepScreenOn = grabando
        callbackAtras.isEnabled = grabando || GrabacionRuta.pendiente || subiendoRuta

        handler.removeCallbacks(relojCronometro)
        relojCronometro.run()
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

    private fun iniciarRuta() {
        if (!ConexionBle.estaConectado) {
            actualizarPantalla()
            return
        }
        val ctx = requireContext()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pedirNotificacionesLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            comenzarRuta()
        }
    }

    private fun comenzarRuta() {
        if (!ConexionBle.estaConectado || GrabacionRuta.grabando) {
            actualizarPantalla()
            return
        }
        tvTiempo.text = Formato.duracion(0L)
        GrabacionRuta.iniciar(Origen.DISPOSITIVO)
    }

    private fun mostrarDialogoGuardarRuta() {
        // El tiempo se para mientras se decide; "Seguir grabando" continúa desde aquí
        GrabacionRuta.pausar()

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
            hint = "Notas (opcional)"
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
        container.addView(tilDescripcion)

        val resumen = "Duración ${Formato.duracion(GrabacionRuta.segundos)} · ${Formato.distancia(GrabacionRuta.distanciaKm())}"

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
                finalizarYEnviarRuta(nombreFinal, descFinal)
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
    }

    private fun cerrarTeclado(view: View) {
        val imm = context?.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private fun finalizarYEnviarRuta(nombreRuta: String, descripcionRuta: String) {
        subiendoRuta = true
        actualizarPantalla()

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
            velocidadMaxima = puntos.maxOfOrNull { it.velocidad } ?: 0.0,
            inclinacionMaxima = puntos.maxOfOrNull { it.inclinacion } ?: 0.0,
            inclinacionMaxIzquierda = GrabacionRuta.maximos.izquierda,
            inclinacionMaxDerecha = GrabacionRuta.maximos.derecha,
            origen = (GrabacionRuta.origen ?: Origen.DISPOSITIVO).name,
            puntos = puntos,
            // El servidor asocia la ruta a la moto que lleva este dispositivo
            dispositivoSerie = ConexionBle.serieConectada
        )

        val token = SessionManager(requireContext()).obtenerToken() ?: ""

        RetrofitClient.api.guardarRuta("Bearer $token", nuevaRuta).enqueue(object : Callback<Long> {
            override fun onResponse(call: Call<Long>, response: Response<Long>) {
                subiendoRuta = false
                val idRuta = response.body()
                if (response.isSuccessful) {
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
                    errorAlGuardar(nombreRuta, descripcionRuta)
                }
            }

            override fun onFailure(call: Call<Long>, t: Throwable) {
                subiendoRuta = false
                errorAlGuardar(nombreRuta, descripcionRuta)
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
            velocidadMaxima = ruta.velocidadMaxima,
            inclinacionMaxima = ruta.inclinacionMaxima
        )
        startActivity(Intent(ctx, RutaDetalleActivity::class.java).putExtra(RutaDetalleActivity.EXTRA_RUTA, resumen))
    }

    /** Si falla la subida, la ruta no se pierde: sigue en el móvil (también en disco) y se puede reintentar. */
    private fun errorAlGuardar(nombreRuta: String, descripcionRuta: String) {
        actualizarPantalla()
        mostrarMensaje(
            "No se pudo guardar la ruta. Revisa tu conexión.",
            accion = "Reintentar",
            duracion = Snackbar.LENGTH_INDEFINITE
        ) {
            finalizarYEnviarRuta(nombreRuta, descripcionRuta)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(relojCronometro)
        super.onDestroy()
    }
}

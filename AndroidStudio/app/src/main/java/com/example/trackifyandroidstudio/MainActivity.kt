package com.example.trackifyandroidstudio

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.snackbar.Snackbar

class MainActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager

    private lateinit var inicioFragment: InicioFragment
    private lateinit var historialFragment: HistorialFragment
    private lateinit var telemetriaFragment: TelemetriaFragment
    private lateinit var estadisticasFragment: EstadisticasFragment
    private lateinit var perfilFragment: PerfilFragment
    private lateinit var fragmentActivo: Fragment

    /** La última pestaña que no era Grabar: a ella se va al minimizar la ruta. */
    private var ultimaPestana = R.id.nav_inicio
    private var tecladoAbierto = false
    /** "Ver ruta", en el aviso de recién guardada. */
    private val verRutaGuardada = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) { // la ha cambiado o eliminado
            historialFragment.recargarSiExiste()
            it.data?.getStringExtra(RutaDetalleActivity.EXTRA_MENSAJE)?.let { mensaje -> avisar(mensaje) }
        }
    }
    private val handler = Handler(Looper.getMainLooper())
    private val relojMiniRuta = object : Runnable {
        override fun run() {
            actualizarBarras()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sessionManager = SessionManager(this)
        if (sessionManager.obtenerToken() == null) {
            if (!sessionManager.isOnboardingCompletado()) {
                startActivity(Intent(this, OnboardingActivity::class.java))
                finish()
                return
            }
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        enableEdgeToEdge() // el mapa de Grabar llega hasta arriba, por detrás de la barra de estado
        setContentView(R.layout.activity_main)

        // Lista de dispositivos Trackify de la cuenta al día (la conexión BLE solo acepta esos)
        DispositivosBle.sincronizar(this)
        Comunidad.sincronizar(this)
        RutasPendientes.subirSiHay(this) // también al volver desde recientes, si Android había cerrado la app

        val fragmentContainer = findViewById<View>(R.id.fragmentContainer)
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavigation)

        ViewCompat.setOnApplyWindowInsetsListener(fragmentContainer) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(bottom = systemBars.bottom)
            // Con el teclado abierto (buscar en Rutas) la barra se le subía encima
            val teclado = insets.isVisible(WindowInsetsCompat.Type.ime())
            if (teclado != tecladoAbierto) {
                tecladoAbierto = teclado
                view.post { actualizarBarras() }
            }
            insets
        }
        // Arriba, cada pestaña deja su hueco: en Grabar el mapa llega hasta el borde, por detrás de la barra de estado
        supportFragmentManager.registerFragmentLifecycleCallbacks(object : FragmentManager.FragmentLifecycleCallbacks() {
            override fun onFragmentViewCreated(fm: FragmentManager, f: Fragment, v: View, savedInstanceState: Bundle?) {
                if (f is TelemetriaFragment) return
                ViewCompat.setOnApplyWindowInsetsListener(v) { view, insets ->
                    val arriba = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
                    view.updateLayoutParams<ViewGroup.MarginLayoutParams> { topMargin = arriba }
                    insets
                }
                ViewCompat.requestApplyInsets(v)
            }
        }, false)

        // La barra flota encima de los botones de Android; sin esto Material le sumaría su hueco por dentro
        ViewCompat.setOnApplyWindowInsetsListener(bottomNav) { _, insets -> insets }
        val margenBarra = resources.getDimensionPixelSize(R.dimen.barra_margen)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.barraPestanas)) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updateLayoutParams<ViewGroup.MarginLayoutParams> { bottomMargin = margenBarra + systemBars.bottom }
            insets
        }

        if (savedInstanceState == null) {
            inicioFragment = InicioFragment()
            historialFragment = HistorialFragment()
            telemetriaFragment = TelemetriaFragment()
            estadisticasFragment = EstadisticasFragment()
            perfilFragment = PerfilFragment()

            GrabacionRuta.inicializar(this) // lee la ruta que se quedara a medias
            val enGrabar = abrirEnGrabar(GrabacionRuta.grabando, GrabacionRuta.pendiente, GrabacionRuta.subiendo)
            fragmentActivo = if (enGrabar) telemetriaFragment else inicioFragment

            val alta = supportFragmentManager.beginTransaction()
            listOf(
                perfilFragment to "PERFIL", estadisticasFragment to "ESTADISTICAS", telemetriaFragment to "TELEMETRIA",
                historialFragment to "HISTORIAL", inicioFragment to "INICIO"
            ).forEach { (fragment, etiqueta) ->
                alta.add(R.id.fragmentContainer, fragment, etiqueta)
                if (fragment !== fragmentActivo) alta.hide(fragment)
            }
            alta.commit()
            // Antes de escuchar a la barra: así no se anima
            bottomNav.selectedItemId = if (enGrabar) R.id.nav_telemetria else R.id.nav_inicio
        } else {
            ultimaPestana = savedInstanceState.getInt(CLAVE_ULTIMA_PESTANA, R.id.nav_inicio)
            inicioFragment = (supportFragmentManager.findFragmentByTag("INICIO") as? InicioFragment)
                ?: InicioFragment()
            historialFragment = (supportFragmentManager.findFragmentByTag("HISTORIAL") as? HistorialFragment)
                ?: HistorialFragment()
            telemetriaFragment = (supportFragmentManager.findFragmentByTag("TELEMETRIA") as? TelemetriaFragment)
                ?: TelemetriaFragment()
            estadisticasFragment =
                (supportFragmentManager.findFragmentByTag("ESTADISTICAS") as? EstadisticasFragment)
                    ?: EstadisticasFragment()
            perfilFragment = (supportFragmentManager.findFragmentByTag("PERFIL") as? PerfilFragment)
                ?: PerfilFragment()

            // Si lo guardó una versión anterior, puede faltar alguna pestaña
            val faltan = listOf(
                inicioFragment to "INICIO", historialFragment to "HISTORIAL", telemetriaFragment to "TELEMETRIA",
                estadisticasFragment to "ESTADISTICAS", perfilFragment to "PERFIL"
            ).filterNot { it.first.isAdded }
            if (faltan.isNotEmpty()) supportFragmentManager.beginTransaction().apply {
                faltan.forEach { (fragment, etiqueta) -> add(R.id.fragmentContainer, fragment, etiqueta).hide(fragment) }
            }.commit()

            // Al rehacerse la pantalla (cambio de tema, giro) la barra aún no ha recuperado su pestaña:
            // la activa es la que no estaba oculta
            fragmentActivo = listOf(inicioFragment, historialFragment, estadisticasFragment, perfilFragment)
                .firstOrNull { it.isAdded && !it.isHidden } ?: telemetriaFragment
        }

        // Al colocarse la barra (primera vez, giro, volver de en marcha) el fondo va a su pestaña sin animar
        bottomNav.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            bottomNav.post { moverIndicador(bottomNav, bottomNav.selectedItemId, animar = false) }
        }

        // Alguien quiere seguirte
        Comunidad.solicitudes.observe(this) { cuantas ->
            if (cuantas == 0) bottomNav.removeBadge(R.id.nav_inicio)
            else bottomNav.getOrCreateBadge(R.id.nav_inicio).setContentDescriptionNumberless("Tienes solicitudes pendientes")
        }

        findViewById<View>(R.id.btnMiniAmpliar).setOnClickListener { irAGrabar() }
        findViewById<View>(R.id.miniRuta).setOnClickListener { irAGrabar() }
        findViewById<View>(R.id.btnMiniDescartar).setOnClickListener {
            confirmarDescartarRuta(this) {
                GrabacionRuta.terminar()
                actualizarBarras()
            }
        }

        bottomNav.setOnItemSelectedListener { item ->
            val destino = when (item.itemId) {
                R.id.nav_inicio -> inicioFragment
                R.id.nav_rutas -> {
                    historialFragment.recargarSiExiste()
                    historialFragment
                }
                R.id.nav_telemetria -> telemetriaFragment
                R.id.nav_estadisticas -> estadisticasFragment
                R.id.nav_perfil -> perfilFragment
                else -> return@setOnItemSelectedListener false
            }
            moverIndicador(bottomNav, item.itemId, animar = true)
            cambiarFragment(destino)
            if (item.itemId != R.id.nav_telemetria) ultimaPestana = item.itemId
            actualizarBarras()
            true
        }
    }

    override fun onResume() {
        super.onResume()
        if (::telemetriaFragment.isInitialized) relojMiniRuta.run()
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(relojMiniRuta)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(CLAVE_ULTIMA_PESTANA, ultimaPestana)
    }

    /** Usado por estados vacíos (p. ej. "Iniciar mi primera ruta" en el historial). */
    fun irAGrabar() {
        findViewById<BottomNavigationView>(R.id.bottomNavigation).selectedItemId = R.id.nav_telemetria
    }

    /** "Ver todas", desde Inicio. */
    fun irARutas() {
        findViewById<BottomNavigationView>(R.id.bottomNavigation).selectedItemId = R.id.nav_rutas
    }

    /**
     * Al volver de Guardar ruta: a Inicio si ya la ven los demás y, si no, a Rutas. [ruta] es null si aún no se ha subido.
     * En el siguiente turno: si Android ha rehecho la pantalla mientras tanto, la barra aún no ha recuperado su pestaña.
     */
    fun alGuardarRuta(mensaje: String, ruta: RutaResponse?, publicada: Boolean) {
        val barra = findViewById<BottomNavigationView>(R.id.bottomNavigation)
        // Puede que el servidor no la haya dejado publicar: que la próxima no lo ofrezca si ya no está en la comunidad
        if (!publicada && sessionManager.enComunidad()) Comunidad.sincronizar(this)
        barra.post {
            if (isDestroyed) return@post
            barra.selectedItemId = if (publicada) R.id.nav_inicio else R.id.nav_rutas
            avisar(mensaje, ruta)
        }
    }

    private fun avisar(mensaje: String, ruta: RutaResponse? = null) {
        Snackbar.make(findViewById(R.id.fragmentContainer), mensaje, Snackbar.LENGTH_LONG).encimaDeLaBarra(this).apply {
            if (ruta != null) setAction("Ver ruta") {
                verRutaGuardada.launch(
                    Intent(this@MainActivity, RutaDetalleActivity::class.java).putExtra(RutaDetalleActivity.EXTRA_RUTA, ruta)
                )
            }
        }.show()
    }

    /** Para vincular un dispositivo desde Grabar: las motos están en Perfil. */
    fun irAPerfil() {
        findViewById<BottomNavigationView>(R.id.bottomNavigation).selectedItemId = R.id.nav_perfil
    }

    /** La flecha de Grabar (o atrás) con la ruta en marcha: se vuelve a las pestañas sin parar nada. */
    fun minimizarRuta() {
        findViewById<BottomNavigationView>(R.id.bottomNavigation).selectedItemId = ultimaPestana
    }

    /**
     * Grabar con la ruta en marcha ocupa toda la pantalla, sin pestañas. En las demás pestañas van
     * las pestañas y, encima, la pestañita de la ruta.
     */
    fun actualizarBarras() {
        val enGrabar = fragmentActivo === telemetriaFragment
        val grabando = GrabacionRuta.grabando
        findViewById<View>(R.id.barraPestanas).isVisible = !(grabando && enGrabar) && !tecladoAbierto

        val enPausa = GrabacionRuta.enParada && GrabacionRuta.fuente?.apagada == false
        val estado = estadoMiniRuta(grabando, GrabacionRuta.pendiente, GrabacionRuta.subiendo, enPausa, enGrabar)
        val mini = findViewById<View>(R.id.miniRuta)
        mini.isVisible = estado != null && !tecladoAbierto
        // En las otras pestañas también se respeta "Mantener la pantalla encendida"
        mini.keepScreenOn = grabando && Ajustes.pantallaEncendida(this)
        dejarHueco(estado != null)
        if (estado == null) return

        val conTiempo = estado != EstadoMiniRuta.GUARDANDO
        findViewById<TextView>(R.id.tvMiniEstado).text =
            if (conTiempo) "${estado.texto} ${Formato.duracion(GrabacionRuta.segundos)}" else estado.texto
        findViewById<TextView>(R.id.tvMiniDistancia).text = Formato.distancia(GrabacionRuta.distanciaKm())
        val color = when (estado) {
            EstadoMiniRuta.GRABANDO, EstadoMiniRuta.SIN_GUARDAR -> R.color.md_theme_error
            else -> R.color.md_theme_onSurfaceVariant
        }
        findViewById<View>(R.id.vMiniPunto).backgroundTintList =
            ColorStateList.valueOf(ContextCompat.getColor(this, color))
        findViewById<View>(R.id.btnMiniDescartar).isVisible = estado != EstadoMiniRuta.GUARDANDO
    }

    /** Lo de abajo de cada pestaña (marcado con "huecoBarra") deja sitio también a la pestañita. */
    private fun dejarHueco(conMiniRuta: Boolean) {
        val extra = if (conMiniRuta) {
            resources.getDimensionPixelSize(R.dimen.mini_alto) + resources.getDimensionPixelSize(R.dimen.mini_separacion)
        } else 0
        val hueco = resources.getDimensionPixelSize(R.dimen.hueco_barra) + extra
        fun recorrer(vista: View) {
            if (vista.tag == "huecoBarra" && vista.paddingBottom != hueco) vista.updatePadding(bottom = hueco)
            if (vista is ViewGroup) (0 until vista.childCount).forEach { recorrer(vista.getChildAt(it)) }
        }
        recorrer(findViewById(R.id.fragmentContainer))
    }

    private fun moverIndicador(barra: BottomNavigationView, id: Int, animar: Boolean) {
        val pestana = barra.findViewById<View>(id) ?: return
        val menu = pestana.parent as View
        if (pestana.width == 0) return
        val indicador = findViewById<View>(R.id.indicadorPestana)
        val margen = (2 * resources.displayMetrics.density).toInt()
        val ancho = pestana.width - 2 * margen
        if (indicador.layoutParams.width != ancho) indicador.updateLayoutParams { width = ancho }
        val x = (menu.left + pestana.left + margen).toFloat()
        // Grabar ya es un círculo azul: detrás asomaría
        val alfa = if (id == R.id.nav_telemetria) 0f else 1f
        indicador.animate().cancel()
        if (animar) {
            indicador.animate().translationX(x).alpha(alfa).setDuration(280L).setInterpolator(OvershootInterpolator(0.8f)).start()
        } else {
            indicador.translationX = x
            indicador.alpha = alfa
        }
    }

    private fun cambiarFragment(destino: Fragment) {
        if (destino === fragmentActivo) return
        val orden = listOf(inicioFragment, historialFragment, telemetriaFragment, estadisticasFragment, perfilFragment)
        val entrada = if (orden.indexOf(destino) > orden.indexOf(fragmentActivo)) R.anim.pestana_entrar_derecha
        else R.anim.pestana_entrar_izquierda
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(entrada, 0)
            .hide(fragmentActivo)
            .show(destino)
            .commit()
        fragmentActivo = destino
    }

    private companion object {
        const val CLAVE_ULTIMA_PESTANA = "ultimaPestana"
    }
}
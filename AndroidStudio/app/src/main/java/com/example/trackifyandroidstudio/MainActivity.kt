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

class MainActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager

    private lateinit var telemetriaFragment: TelemetriaFragment
    private lateinit var historialFragment: HistorialFragment
    private lateinit var comunidadFragment: ComunidadFragment
    private lateinit var estadisticasFragment: EstadisticasFragment
    private lateinit var perfilFragment: PerfilFragment
    private lateinit var fragmentActivo: Fragment

    /** La última pestaña que no era Grabar: a ella se va al minimizar la ruta. */
    private var ultimaPestana = R.id.nav_rutas
    private var tecladoAbierto = false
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
        if (savedInstanceState == null) RutasPendientes.subirSiHay(this)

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
            telemetriaFragment = TelemetriaFragment()
            historialFragment = HistorialFragment()
            comunidadFragment = ComunidadFragment()
            estadisticasFragment = EstadisticasFragment()
            perfilFragment = PerfilFragment()
            fragmentActivo = telemetriaFragment

            supportFragmentManager.beginTransaction()
                .add(R.id.fragmentContainer, perfilFragment, "PERFIL").hide(perfilFragment)
                .add(R.id.fragmentContainer, estadisticasFragment, "ESTADISTICAS").hide(estadisticasFragment)
                .add(R.id.fragmentContainer, comunidadFragment, "COMUNIDAD").hide(comunidadFragment)
                .add(R.id.fragmentContainer, historialFragment, "HISTORIAL").hide(historialFragment)
                .add(R.id.fragmentContainer, telemetriaFragment, "TELEMETRIA")
                .commit()
        } else {
            telemetriaFragment = (supportFragmentManager.findFragmentByTag("TELEMETRIA") as? TelemetriaFragment)
                ?: TelemetriaFragment()
            historialFragment = (supportFragmentManager.findFragmentByTag("HISTORIAL") as? HistorialFragment)
                ?: HistorialFragment()
            comunidadFragment = (supportFragmentManager.findFragmentByTag("COMUNIDAD") as? ComunidadFragment)
                ?: ComunidadFragment()
            estadisticasFragment =
                (supportFragmentManager.findFragmentByTag("ESTADISTICAS") as? EstadisticasFragment)
                    ?: EstadisticasFragment()
            perfilFragment = (supportFragmentManager.findFragmentByTag("PERFIL") as? PerfilFragment)
                ?: PerfilFragment()

            // Al rehacerse la pantalla (cambio de tema, giro) la barra aún no ha recuperado su pestaña:
            // la activa es la que no estaba oculta
            fragmentActivo = listOf(historialFragment, comunidadFragment, estadisticasFragment, perfilFragment)
                .firstOrNull { it.isAdded && !it.isHidden } ?: telemetriaFragment
        }

        // Al colocarse la barra (primera vez, giro, volver de en marcha) el fondo va a su pestaña sin animar
        bottomNav.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            bottomNav.post { moverIndicador(bottomNav, bottomNav.selectedItemId, animar = false) }
        }

        // Alguien quiere seguirte
        Comunidad.solicitudes.observe(this) { cuantas ->
            if (cuantas == 0) bottomNav.removeBadge(R.id.nav_comunidad)
            else bottomNav.getOrCreateBadge(R.id.nav_comunidad).setContentDescriptionNumberless("Tienes solicitudes pendientes")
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
                R.id.nav_telemetria -> telemetriaFragment
                R.id.nav_rutas -> {
                    historialFragment.recargarSiExiste()
                    historialFragment
                }
                R.id.nav_comunidad -> comunidadFragment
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

    /** Usado por estados vacíos (p. ej. "Iniciar mi primera ruta" en el historial). */
    fun irAGrabar() {
        findViewById<BottomNavigationView>(R.id.bottomNavigation).selectedItemId = R.id.nav_telemetria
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
        indicador.animate().cancel()
        if (animar) {
            indicador.animate().translationX(x).setDuration(280L).setInterpolator(OvershootInterpolator(0.8f)).start()
        } else {
            indicador.translationX = x
        }
    }

    private fun cambiarFragment(destino: Fragment) {
        if (destino === fragmentActivo) return
        val orden = listOf(telemetriaFragment, historialFragment, comunidadFragment, estadisticasFragment, perfilFragment)
        val entrada = if (orden.indexOf(destino) > orden.indexOf(fragmentActivo)) R.anim.pestana_entrar_derecha
        else R.anim.pestana_entrar_izquierda
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(entrada, 0)
            .hide(fragmentActivo)
            .show(destino)
            .commit()
        fragmentActivo = destino
    }
}
package com.example.trackifyandroidstudio

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView

class MainActivity : AppCompatActivity() {

    private lateinit var sessionManager: SessionManager

    private lateinit var telemetriaFragment: TelemetriaFragment
    private lateinit var historialFragment: HistorialFragment
    private lateinit var estadisticasFragment: EstadisticasFragment
    private lateinit var perfilFragment: PerfilFragment
    private lateinit var fragmentActivo: Fragment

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

        setContentView(R.layout.activity_main)

        // Lista de dispositivos Trackify de la cuenta al día (la conexión BLE solo acepta esos)
        DispositivosBle.sincronizar(this)

        val fragmentContainer = findViewById<View>(R.id.fragmentContainer)
        val bottomNav = findViewById<BottomNavigationView>(R.id.bottomNavigation)

        ViewCompat.setOnApplyWindowInsetsListener(fragmentContainer) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = systemBars.top, bottom = systemBars.bottom)
            insets
        }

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
            estadisticasFragment = EstadisticasFragment()
            perfilFragment = PerfilFragment()
            fragmentActivo = telemetriaFragment

            supportFragmentManager.beginTransaction()
                .add(R.id.fragmentContainer, perfilFragment, "PERFIL").hide(perfilFragment)
                .add(R.id.fragmentContainer, estadisticasFragment, "ESTADISTICAS").hide(estadisticasFragment)
                .add(R.id.fragmentContainer, historialFragment, "HISTORIAL").hide(historialFragment)
                .add(R.id.fragmentContainer, telemetriaFragment, "TELEMETRIA")
                .commit()
        } else {
            telemetriaFragment = (supportFragmentManager.findFragmentByTag("TELEMETRIA") as? TelemetriaFragment)
                ?: TelemetriaFragment()
            historialFragment = (supportFragmentManager.findFragmentByTag("HISTORIAL") as? HistorialFragment)
                ?: HistorialFragment()
            estadisticasFragment =
                (supportFragmentManager.findFragmentByTag("ESTADISTICAS") as? EstadisticasFragment)
                    ?: EstadisticasFragment()
            perfilFragment = (supportFragmentManager.findFragmentByTag("PERFIL") as? PerfilFragment)
                ?: PerfilFragment()

            // Al rehacerse la pantalla (cambio de tema, giro) la barra aún no ha recuperado su pestaña:
            // la activa es la que no estaba oculta
            fragmentActivo = listOf(historialFragment, estadisticasFragment, perfilFragment)
                .firstOrNull { it.isAdded && !it.isHidden } ?: telemetriaFragment
        }

        // Al colocarse la barra (primera vez, giro, volver de en marcha) el fondo va a su pestaña sin animar
        bottomNav.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            bottomNav.post { moverIndicador(bottomNav, bottomNav.selectedItemId, animar = false) }
        }

        bottomNav.setOnItemSelectedListener { item ->
            val destino = when (item.itemId) {
                R.id.nav_telemetria -> telemetriaFragment
                R.id.nav_rutas -> {
                    historialFragment.recargarSiExiste()
                    historialFragment
                }
                R.id.nav_estadisticas -> estadisticasFragment
                R.id.nav_perfil -> perfilFragment
                else -> return@setOnItemSelectedListener false
            }
            moverIndicador(bottomNav, item.itemId, animar = true)
            cambiarFragment(destino)
            true
        }
    }

    /** Usado por estados vacíos (p. ej. "Iniciar mi primera ruta" en el historial). */
    fun irAGrabar() {
        findViewById<BottomNavigationView>(R.id.bottomNavigation).selectedItemId = R.id.nav_telemetria
    }

    /** Para vincular un dispositivo desde Grabar: las motos están en Perfil. */
    fun irAPerfil() {
        findViewById<BottomNavigationView>(R.id.bottomNavigation).selectedItemId = R.id.nav_perfil
    }

    /** Con la ruta en marcha solo se ve Grabar, sin pestañas. */
    fun modoEnMarcha(enMarcha: Boolean) {
        findViewById<View>(R.id.barraPestanas).isVisible = !enMarcha
        if (enMarcha && fragmentActivo !== telemetriaFragment) irAGrabar()
    }

    private fun moverIndicador(barra: BottomNavigationView, id: Int, animar: Boolean) {
        val pestana = barra.findViewById<View>(id) ?: return
        val menu = pestana.parent as View
        if (pestana.width == 0) return
        val indicador = findViewById<View>(R.id.indicadorPestana)
        val margen = (6 * resources.displayMetrics.density).toInt()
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
        val orden = listOf(telemetriaFragment, historialFragment, estadisticasFragment, perfilFragment)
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
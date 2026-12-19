package com.example.trackifyandroidstudio

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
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
            view.updatePadding(top = systemBars.top)
            insets
        }

        ViewCompat.setOnApplyWindowInsetsListener(bottomNav) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(bottom = systemBars.bottom)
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
            cambiarFragment(destino)
            true
        }
    }

    /** Usado por estados vacíos (p. ej. "Iniciar mi primera ruta" en el historial). */
    fun irATelemetria() {
        findViewById<BottomNavigationView>(R.id.bottomNavigation).selectedItemId = R.id.nav_telemetria
    }

    private fun cambiarFragment(destino: Fragment) {
        if (destino === fragmentActivo) return
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(R.anim.pestana_entrar, 0)
            .hide(fragmentActivo)
            .show(destino)
            .commit()
        fragmentActivo = destino
    }
}
package com.example.trackifyandroidstudio

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator

class CalibracionActivity : AppCompatActivity() {

    private lateinit var tvPasoBadge: TextView
    private lateinit var progressCalibracion: LinearProgressIndicator
    private lateinit var tvInclinacion: TextView
    private lateinit var tvEstadoAngulo: TextView
    private lateinit var tvTitulo: TextView
    private lateinit var tvInstruccion: TextView
    private lateinit var tvAlerta: TextView
    private lateinit var layoutCapturando: LinearLayout
    private lateinit var tvCapturandoTexto: TextView
    private lateinit var btnAccion: MaterialButton
    private lateinit var btnSecundario: MaterialButton

    private var pasoActual = 1
    private var esperandoRespuesta = false
    private var inclinacionActual = 0.0
    private val handler = Handler(Looper.getMainLooper())
    private var timeoutRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calibracion)

        val appBar = findViewById<AppBarLayout>(R.id.appBarCalibracion)
        val scroll = findViewById<View>(R.id.scrollCalibracion)
        ViewCompat.setOnApplyWindowInsetsListener(appBar) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = systemBars.top)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(bottom = systemBars.bottom)
            insets
        }

        findViewById<MaterialToolbar>(R.id.topAppBarCalibracion).setNavigationOnClickListener {
            finish()
        }

        tvPasoBadge = findViewById(R.id.tvCalibracionPasoBadge)
        progressCalibracion = findViewById(R.id.progressCalibracion)
        tvInclinacion = findViewById(R.id.tvCalibracionInclinacion)
        tvEstadoAngulo = findViewById(R.id.tvCalibracionEstadoAngulo)
        tvTitulo = findViewById(R.id.tvCalibracionTitulo)
        tvInstruccion = findViewById(R.id.tvCalibracionInstruccion)
        tvAlerta = findViewById(R.id.tvCalibracionAlerta)
        layoutCapturando = findViewById(R.id.layoutCalibracionCapturando)
        tvCapturandoTexto = findViewById(R.id.tvCalibracionCapturandoTexto)
        btnAccion = findViewById(R.id.btnCalibracionAccion)
        btnSecundario = findViewById(R.id.btnCalibracionSecundario)

        btnAccion.setOnClickListener { ejecutarPasoActual() }
        btnSecundario.setOnClickListener {
            if (pasoActual == 2) {
                pasoActual = 1
                tvAlerta.visibility = View.GONE
                actualizarVistaPaso()
            } else {
                finish()
            }
        }

        actualizarVistaPaso()
    }

    override fun onStart() {
        super.onStart()
        TelemetriaFragment.BleTelemetryBridge.onInclinacion = { inclinacion ->
            inclinacionActual = inclinacion
            actualizarInclinacionEnVivo()
        }
        TelemetriaFragment.BleTelemetryBridge.onCalibracionEvento = { evento ->
            manejarEventoCalibracion(evento)
        }
        TelemetriaFragment.BleTelemetryBridge.onConexionCambiada = { conectado ->
            if (!conectado) mostrarDesconectado()
        }
    }

    override fun onStop() {
        super.onStop()
        timeoutRunnable?.let { handler.removeCallbacks(it) }
        TelemetriaFragment.BleTelemetryBridge.onInclinacion = null
        TelemetriaFragment.BleTelemetryBridge.onCalibracionEvento = null
        TelemetriaFragment.BleTelemetryBridge.onConexionCambiada = null
    }

    private fun actualizarInclinacionEnVivo() {
        tvInclinacion.text = Formato.inclinacion(inclinacionActual)
        if (pasoActual <= 0) return // desconectado
        when (pasoActual) {
            1 -> {
                if (inclinacionActual <= 5.0) {
                    tvInclinacion.setTextColor(ContextCompat.getColor(this, R.color.md_theme_secondary))
                    tvEstadoAngulo.text = "Moto recta · Lista para calibrar"
                    tvEstadoAngulo.setTextColor(ContextCompat.getColor(this, R.color.md_theme_secondary))
                } else {
                    tvInclinacion.setTextColor(ContextCompat.getColor(this, R.color.md_theme_onSurface))
                    tvEstadoAngulo.text = "Endereza la moto lo máximo posible"
                    tvEstadoAngulo.setTextColor(ContextCompat.getColor(this, R.color.md_theme_onSurfaceVariant))
                }
            }
            2 -> {
                if (inclinacionActual >= 15.0) {
                    tvInclinacion.setTextColor(ContextCompat.getColor(this, R.color.md_theme_secondary))
                    tvEstadoAngulo.text = "Inclinación suficiente · Ya puedes calibrar"
                    tvEstadoAngulo.setTextColor(ContextCompat.getColor(this, R.color.md_theme_secondary))
                } else {
                    tvInclinacion.setTextColor(ContextCompat.getColor(this, R.color.md_theme_primary))
                    tvEstadoAngulo.text = "Inclina más hacia la derecha (mínimo 15°)"
                    tvEstadoAngulo.setTextColor(ContextCompat.getColor(this, R.color.md_theme_onSurfaceVariant))
                }
            }
            else -> {
                tvInclinacion.setTextColor(ContextCompat.getColor(this, R.color.md_theme_secondary))
                tvEstadoAngulo.text = "Sensor calibrado correctamente"
                tvEstadoAngulo.setTextColor(ContextCompat.getColor(this, R.color.md_theme_secondary))
            }
        }
    }

    private fun actualizarVistaPaso() {
        esperandoRespuesta = false
        layoutCapturando.visibility = View.GONE
        btnAccion.isEnabled = true
        btnSecundario.isEnabled = true

        when (pasoActual) {
            1 -> {
                tvPasoBadge.text = "PASO 1 DE 2"
                progressCalibracion.setProgressCompat(50, true)
                tvTitulo.text = "Mantén la moto recta"
                tvInstruccion.text = "Coloca la moto completamente vertical (sin apoyar en el caballete lateral) y mantenla quieta durante 1 segundo."
                btnAccion.text = "Calibrar posición vertical"
                btnSecundario.visibility = View.VISIBLE
                btnSecundario.text = "Cancelar"
            }
            2 -> {
                tvPasoBadge.text = "PASO 2 DE 2"
                progressCalibracion.setProgressCompat(100, true)
                tvTitulo.text = "Inclina hacia la derecha"
                tvInstruccion.text = "Inclina la moto hacia la derecha más de 15° (entre 15° y 30° es ideal) y mantenla sujeta en esa posición."
                btnAccion.text = "Calibrar inclinación"
                btnSecundario.visibility = View.VISIBLE
                btnSecundario.text = "Repetir paso 1"
            }
            else -> {
                tvPasoBadge.text = "COMPLETADO"
                progressCalibracion.setProgressCompat(100, true)
                tvTitulo.text = "¡Calibración completada!"
                tvInstruccion.text = "El dispositivo ha guardado la calibración. Ya puedes salir a rodar."
                tvAlerta.visibility = View.GONE
                btnAccion.text = "Hecho"
                btnSecundario.visibility = View.GONE
            }
        }
        actualizarInclinacionEnVivo()
    }

    private fun ejecutarPasoActual() {
        if (pasoActual == 3) {
            finish()
            return
        }

        val conectado = TelemetriaFragment.BleTelemetryBridge.estaConectado?.invoke() == true
        if (!conectado) {
            mostrarDesconectado()
            return
        }

        val comando = if (pasoActual == 1) "C1" else "C2"
        tvAlerta.visibility = View.GONE
        tvCapturandoTexto.text = if (pasoActual == 1) {
            "Guardando posición vertical..."
        } else {
            "Verificando inclinación y guardando..."
        }

        esperandoRespuesta = true
        layoutCapturando.visibility = View.VISIBLE
        btnAccion.isEnabled = false
        btnSecundario.isEnabled = false

        TelemetriaFragment.BleTelemetryBridge.enviarComando?.invoke(comando)

        timeoutRunnable?.let { handler.removeCallbacks(it) }
        val fallback = Runnable {
            if (!esperandoRespuesta) return@Runnable
            esperandoRespuesta = false
            if (pasoActual == 1) {
                pasoActual = 2
                actualizarVistaPaso()
            } else {
                pasoActual = 3
                actualizarVistaPaso()
            }
        }
        timeoutRunnable = fallback
        handler.postDelayed(fallback, 1500L)
    }

    /** Si se pierde la conexión, se explica en la propia pantalla en vez de cerrarla de golpe. */
    private fun mostrarDesconectado() {
        timeoutRunnable?.let { handler.removeCallbacks(it) }
        esperandoRespuesta = false
        layoutCapturando.visibility = View.GONE
        tvAlerta.text = "Se ha perdido la conexión con el dispositivo. Vuelve a conectarlo desde Telemetría para continuar."
        tvAlerta.visibility = View.VISIBLE
        btnAccion.isEnabled = false
        btnSecundario.isEnabled = true
        btnSecundario.visibility = View.VISIBLE
        btnSecundario.text = "Salir"
        pasoActual = 0
    }

    private fun manejarEventoCalibracion(evento: String) {
        if (!esperandoRespuesta) return
        timeoutRunnable?.let { handler.removeCallbacks(it) }
        esperandoRespuesta = false

        when (evento) {
            "CAL_OK_1" -> {
                pasoActual = 2
                tvAlerta.visibility = View.GONE
                actualizarVistaPaso()
            }
            "CAL_ERR_2" -> {
                pasoActual = 2
                tvAlerta.text = "No se ha inclinado lo suficiente. Inclina más la moto a la derecha (mínimo 15°) y vuelve a intentarlo."
                tvAlerta.visibility = View.VISIBLE
                actualizarVistaPaso()
            }
            "CAL_OK_2" -> {
                pasoActual = 3
                tvAlerta.visibility = View.GONE
                actualizarVistaPaso()
            }
        }
    }
}

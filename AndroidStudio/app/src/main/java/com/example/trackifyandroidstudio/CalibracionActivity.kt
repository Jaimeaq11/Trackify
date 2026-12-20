package com.example.trackifyandroidstudio

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton

class CalibracionActivity : AppCompatActivity() {

    private lateinit var tvPasoBadge: TextView
    private lateinit var tvInclinacion: TextView
    private lateinit var tvEstadoAngulo: TextView
    private lateinit var tvTitulo: TextView
    private lateinit var tvInstruccion: TextView
    private lateinit var tvAlerta: TextView
    private lateinit var btnAccion: MaterialButton
    private lateinit var btnSecundario: MaterialButton

    private var pasoActual = 1
    private var esperandoRespuesta = false
    private var inclinacionActual = 0.0
    private val handler = Handler(Looper.getMainLooper())
    private var timeoutRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calibracion)

        prepararPantalla(findViewById(R.id.contenidoPantalla))

        tvPasoBadge = findViewById(R.id.tvCalibracionPasoBadge)
        tvInclinacion = findViewById(R.id.tvCalibracionInclinacion)
        tvEstadoAngulo = findViewById(R.id.tvCalibracionEstadoAngulo)
        tvTitulo = findViewById(R.id.tvCalibracionTitulo)
        tvInstruccion = findViewById(R.id.tvCalibracionInstruccion)
        tvAlerta = findViewById(R.id.tvCalibracionAlerta)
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

    private val observadorBle = object : ConexionBle.Observador {
        override fun onTelemetria(telemetria: Telemetria) {
            inclinacionActual = kotlin.math.abs(telemetria.inclinacion)
            actualizarInclinacionEnVivo()
        }

        override fun onCalibracion(evento: String) {
            manejarEventoCalibracion(evento)
        }

        override fun onEstado(estado: ConexionBle.Estado) {
            if (!ConexionBle.estaConectado) mostrarDesconectado()
        }
    }

    override fun onStart() {
        super.onStart()
        ConexionBle.añadirObservador(observadorBle)
    }

    override fun onStop() {
        super.onStop()
        timeoutRunnable?.let { handler.removeCallbacks(it) }
        ConexionBle.quitarObservador(observadorBle)
    }

    private fun actualizarInclinacionEnVivo() {
        tvInclinacion.text = Formato.inclinacion(inclinacionActual)
        if (pasoActual <= 0) return // desconectado
        when (pasoActual) {
            1 -> {
                if (inclinacionActual <= 5.0) {
                    tvInclinacion.setTextColor(ContextCompat.getColor(this, R.color.estado_listo))
                    tvEstadoAngulo.text = "Moto recta, ya puedes calibrar"
                    tvEstadoAngulo.setTextColor(ContextCompat.getColor(this, R.color.estado_listo))
                } else {
                    tvInclinacion.setTextColor(ContextCompat.getColor(this, R.color.md_theme_onSurface))
                    tvEstadoAngulo.text = "Endereza la moto"
                    tvEstadoAngulo.setTextColor(ContextCompat.getColor(this, R.color.md_theme_onSurfaceVariant))
                }
            }
            2 -> {
                if (inclinacionActual >= 15.0) {
                    tvInclinacion.setTextColor(ContextCompat.getColor(this, R.color.estado_listo))
                    tvEstadoAngulo.text = "Suficiente, ya puedes calibrar"
                    tvEstadoAngulo.setTextColor(ContextCompat.getColor(this, R.color.estado_listo))
                } else {
                    tvInclinacion.setTextColor(ContextCompat.getColor(this, R.color.md_theme_onSurface))
                    tvEstadoAngulo.text = "Inclina más, mínimo 15°"
                    tvEstadoAngulo.setTextColor(ContextCompat.getColor(this, R.color.md_theme_onSurfaceVariant))
                }
            }
            else -> {
                tvInclinacion.setTextColor(ContextCompat.getColor(this, R.color.estado_listo))
                tvEstadoAngulo.text = "Sensor calibrado correctamente"
                tvEstadoAngulo.setTextColor(ContextCompat.getColor(this, R.color.estado_listo))
            }
        }
    }

    private fun actualizarVistaPaso() {
        esperandoRespuesta = false
        btnAccion.isEnabled = true
        btnSecundario.isEnabled = true

        when (pasoActual) {
            1 -> {
                tvPasoBadge.text = "Paso 1 de 2"
                tvTitulo.text = "Mantén la moto recta"
                tvInstruccion.text = "Coloca la moto completamente vertical (sin apoyar en el caballete lateral) y mantenla quieta durante 1 segundo."
                btnAccion.text = "Calibrar recta"
                btnSecundario.visibility = View.VISIBLE
                btnSecundario.text = "Cancelar"
            }
            2 -> {
                tvPasoBadge.text = "Paso 2 de 2"
                tvTitulo.text = "Inclina hacia la derecha"
                tvInstruccion.text = "Inclina la moto hacia la derecha más de 15° (entre 15° y 30° es ideal) y mantenla sujeta en esa posición."
                btnAccion.text = "Calibrar inclinada"
                btnSecundario.visibility = View.VISIBLE
                btnSecundario.text = "Repetir paso 1"
            }
            else -> {
                tvPasoBadge.text = "Listo"
                tvTitulo.text = "Calibración completada"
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

        if (!ConexionBle.estaConectado) {
            mostrarDesconectado()
            return
        }

        val comando = if (pasoActual == 1) "C1" else "C2"
        tvAlerta.visibility = View.GONE

        esperandoRespuesta = true
        btnAccion.isEnabled = false
        btnAccion.text = "Guardando…"
        btnSecundario.isEnabled = false

        ConexionBle.enviarComando(comando)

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
        tvAlerta.text = "Se ha perdido la conexión con el dispositivo. Vuelve a conectarlo desde Grabar para continuar."
        tvAlerta.visibility = View.VISIBLE
        btnAccion.isEnabled = false
        btnAccion.text = "Calibrar"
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

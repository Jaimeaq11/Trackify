package com.example.trackifyandroidstudio

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.trackifyandroidstudio.GuiaCalibracionView.Postura
import com.google.android.material.button.MaterialButton

/**
 * Calibrar el dispositivo en dos pasos. No enseña el ángulo: el dispositivo solo lo mide en marcha y parado manda
 * siempre 0°. Un paso se da por hecho únicamente si el dispositivo lo confirma.
 */
class CalibracionActivity : AppCompatActivity() {

    private companion object {
        /** El dispositivo tarda menos de 1 s; se deja margen por si la conexión va lenta. */
        const val ESPERA_RESPUESTA_MS = 5_000L
    }

    private lateinit var tvPasoBadge: TextView
    private lateinit var tvTitulo: TextView
    private lateinit var tvInstruccion: TextView
    private lateinit var tvAlerta: TextView
    private lateinit var guia: GuiaCalibracionView
    private lateinit var btnAccion: MaterialButton
    private lateinit var btnSecundario: MaterialButton

    private var pasoActual = 1
    private var esperandoRespuesta = false
    private val handler = Handler(Looper.getMainLooper())
    private var timeoutRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_calibracion)

        prepararPantalla(findViewById(R.id.contenidoPantalla))

        tvPasoBadge = findViewById(R.id.tvCalibracionPasoBadge)
        tvTitulo = findViewById(R.id.tvCalibracionTitulo)
        tvInstruccion = findViewById(R.id.tvCalibracionInstruccion)
        tvAlerta = findViewById(R.id.tvCalibracionAlerta)
        guia = findViewById(R.id.guiaCalibracion)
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
        override fun onCalibracion(evento: String) {
            manejarEventoCalibracion(evento)
        }

        override fun onEstado(estado: ConexionBle.Estado) {
            if (!ConexionBle.estaConectado) mostrarDesconectado()
        }
    }

    override fun onStart() {
        super.onStart()
        if (esperandoRespuesta) sinRespuesta() // salió de la pantalla a mitad: la respuesta se ha perdido
        ConexionBle.añadirObservador(observadorBle)
    }

    override fun onStop() {
        super.onStop()
        timeoutRunnable?.let { handler.removeCallbacks(it) }
        ConexionBle.quitarObservador(observadorBle)
    }

    private fun actualizarVistaPaso() {
        esperandoRespuesta = false
        btnAccion.isEnabled = true
        btnSecundario.isEnabled = true
        guia.mostrar(if (pasoActual == 2) Postura.INCLINANDOSE else Postura.RECTA)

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
        if (pasoActual == 2) guia.mostrar(Postura.INCLINADA) // quieta, como tiene que estar la moto

        ConexionBle.enviarComando(comando)

        timeoutRunnable?.let { handler.removeCallbacks(it) }
        val limite = Runnable { if (esperandoRespuesta) sinRespuesta() }
        timeoutRunnable = limite
        handler.postDelayed(limite, ESPERA_RESPUESTA_MS)
    }

    private fun sinRespuesta() {
        actualizarVistaPaso()
        tvAlerta.text = "El dispositivo no ha contestado, así que este paso no se ha guardado. Vuelve a intentarlo."
        tvAlerta.visibility = View.VISIBLE
    }

    /** Si se pierde la conexión, se explica en la propia pantalla en vez de cerrarla de golpe. */
    private fun mostrarDesconectado() {
        timeoutRunnable?.let { handler.removeCallbacks(it) }
        esperandoRespuesta = false
        tvAlerta.text = "Se ha perdido la conexión con el dispositivo. Sal y vuelve a conectarlo para calibrar."
        tvAlerta.visibility = View.VISIBLE
        btnAccion.isEnabled = false
        btnAccion.text = "Calibrar"
        btnSecundario.isEnabled = true
        btnSecundario.visibility = View.VISIBLE
        btnSecundario.text = "Salir"
        pasoActual = 0
    }

    private fun manejarEventoCalibracion(evento: String) {
        // Solo vale la respuesta del paso que se está haciendo
        if (!esperandoRespuesta || !evento.endsWith("_$pasoActual")) return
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

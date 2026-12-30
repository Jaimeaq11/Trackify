package com.example.trackifyandroidstudio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

/**
 * Entrar en la comunidad: qué es, @usuario, normas y tu casa. Devuelve RESULT_OK si al cerrarse ya está dentro.
 * Si las normas han cambiado, a quien ya estaba dentro solo le sale ese paso.
 */
class EntrarComunidadActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_SOLO_NORMAS = "extra_solo_normas"
        private const val PASO = "paso"

        fun intent(context: Context, estado: Estado): Intent =
            Intent(context, EntrarComunidadActivity::class.java).putExtra(EXTRA_SOLO_NORMAS, estado.dentro)
    }

    private enum class Paso(val vista: Int, val boton: String) {
        QUE_ES(R.id.pasoQueEs, "Continuar"),
        NOMBRE(R.id.pasoNombre, "Continuar"),
        NORMAS(R.id.pasoNormas, "Entrar en la comunidad"),
        CASA(R.id.pasoCasa, "Marcar mi casa")
    }

    private var paso = Paso.QUE_ES
    private var enviando = false
    private val soloNormas by lazy { intent.getBooleanExtra(EXTRA_SOLO_NORMAS, false) }

    private val btnSeguir by lazy { findViewById<MaterialButton>(R.id.btnSeguir) }
    private val tilUsuario by lazy { findViewById<TextInputLayout>(R.id.tilUsuario) }
    private val etUsuario by lazy { findViewById<TextInputEditText>(R.id.etUsuario) }
    private val cbEdad by lazy { findViewById<MaterialCheckBox>(R.id.cbEdad) }
    private val cbNormas by lazy { findViewById<MaterialCheckBox>(R.id.cbNormas) }
    private val tvFaltaMarcar by lazy { findViewById<TextView>(R.id.tvFaltaMarcar) }

    private val marcarCasa = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) terminar()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_entrar_comunidad)
        findViewById<View>(R.id.contenidoEntrar).dejarSitioBarras()
        findViewById<View>(R.id.btnVolver).setOnClickListener { volver() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = volver()
        })
        findViewById<View>(R.id.btnLeerNormas).setOnClickListener { abrirWeb("normas") }
        findViewById<View>(R.id.btnLeerPrivacidad).setOnClickListener { abrirWeb("privacidad") }
        findViewById<View>(R.id.btnAhoraNo).setOnClickListener { terminar() }
        etUsuario.doAfterTextChanged { tilUsuario.error = null }
        etUsuario.setOnEditorActionListener { _, _, _ -> seguir(); true }
        listOf(cbEdad, cbNormas).forEach { it.setOnCheckedChangeListener { _, _ -> tvFaltaMarcar.isVisible = false } }
        btnSeguir.setOnClickListener { seguir() }

        if (soloNormas) {
            findViewById<TextView>(R.id.tvTituloNormas).text = "Las normas han cambiado"
            findViewById<TextView>(R.id.tvTextoNormas).text = "Léelas y acéptalas para seguir en la comunidad."
            cbEdad.isVisible = false
        }
        ir(savedInstanceState?.getInt(PASO)?.let { Paso.entries[it] } ?: if (soloNormas) Paso.NORMAS else Paso.QUE_ES)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(PASO, paso.ordinal)
    }

    private fun ir(nuevo: Paso) {
        paso = nuevo
        Paso.entries.forEach { findViewById<View>(it.vista).isVisible = it == paso }
        findViewById<NestedScrollView>(R.id.scrollEntrar).scrollTo(0, 0)
        findViewById<LinearProgressIndicator>(R.id.progresoEntrar).apply {
            isVisible = !soloNormas
            max = Paso.entries.size
            setProgressCompat(paso.ordinal + 1, true)
        }
        // Al llegar a la casa ya está dentro: no hay paso anterior al que volver
        findViewById<View>(R.id.btnVolver).visibility = if (paso == Paso.CASA) View.INVISIBLE else View.VISIBLE
        findViewById<View>(R.id.btnAhoraNo).isVisible = paso == Paso.CASA
        pintarBoton()
    }

    private fun pintarBoton() {
        btnSeguir.isEnabled = !enviando
        btnSeguir.text = when {
            enviando && soloNormas -> "Guardando…"
            enviando -> "Entrando…"
            soloNormas -> "Aceptar las normas"
            else -> paso.boton
        }
    }

    private fun seguir() {
        when (paso) {
            Paso.QUE_ES -> ir(Paso.NOMBRE)
            Paso.NOMBRE -> {
                val error = errorNombreUsuario(usuario())
                tilUsuario.error = error
                if (error == null) {
                    getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(etUsuario.windowToken, 0)
                    ir(Paso.NORMAS)
                }
            }
            Paso.NORMAS -> if (cbNormas.isChecked && (soloNormas || cbEdad.isChecked)) enviar() else {
                tvFaltaMarcar.text = if (soloNormas) "Marca la casilla para seguir" else "Marca las dos casillas para entrar"
                tvFaltaMarcar.isVisible = true
            }
            Paso.CASA -> marcarCasa.launch(SitioOcultoActivity.intent(this, primero = true))
        }
    }

    private fun usuario() = etUsuario.text?.toString()?.trim()?.lowercase().orEmpty()

    private fun enviar() {
        enviando = true
        pintarBoton()
        val llamada = if (soloNormas) RetrofitClient.comunidad.aceptarNormas(Normas(Comunidad.VERSION_NORMAS))
        else RetrofitClient.comunidad.entrar(Entrada(usuario(), mayorDe16 = cbEdad.isChecked, normas = Comunidad.VERSION_NORMAS))
        llamada.responder(this, alFallar = { motivo ->
            enviando = false
            pintarBoton()
            if (!soloNormas && esDelNombreUsuario(motivo)) {
                ir(Paso.NOMBRE)
                tilUsuario.error = motivo
            } else {
                Snackbar.make(btnSeguir, motivo, Snackbar.LENGTH_LONG).setAnchorView(btnSeguir).show()
            }
        }) { estado ->
            enviando = false
            estado?.let { Comunidad.guardar(this, it) }
            if (soloNormas) terminar() else ir(Paso.CASA)
        }
    }

    private fun volver() {
        when {
            enviando -> return
            paso == Paso.CASA -> terminar()
            paso == Paso.QUE_ES || soloNormas -> finish()
            else -> ir(Paso.entries[paso.ordinal - 1])
        }
    }

    private fun terminar() {
        setResult(RESULT_OK)
        finish()
    }
}

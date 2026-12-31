package com.example.trackifyandroidstudio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import com.google.android.material.button.MaterialButton
import com.google.android.material.checkbox.MaterialCheckBox
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText

/**
 * Entrar en la comunidad: qué es, @usuario y si la cuenta es pública, normas y tu casa. Devuelve RESULT_OK si al cerrarse ya está dentro.
 * Si las normas han cambiado, a quien ya estaba dentro solo le sale ese paso.
 */
class EntrarComunidadActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_SOLO_NORMAS = "extra_solo_normas"
        private const val PASO = "paso"
        private const val ENVIANDO = "enviando"
        private const val SIN_CONFIRMAR = "sin_confirmar"
        private const val ESPERA_AL_SALIR_MS = 5000L

        fun intent(context: Context, estado: Estado): Intent = intent(context).putExtra(EXTRA_SOLO_NORMAS, estado.dentro)

        /** Para quien aún no ha entrado. */
        fun intent(context: Context): Intent = Intent(context, EntrarComunidadActivity::class.java)
    }

    private enum class Paso(val vista: Int, val boton: String) {
        QUE_ES(R.id.pasoQueEs, "Continuar"),
        NOMBRE(R.id.pasoNombre, "Continuar"),
        NORMAS(R.id.pasoNormas, "Entrar en la comunidad"),
        CASA(R.id.pasoCasa, "Marcar mi casa")
    }

    private var paso = Paso.QUE_ES
    private var enviando = false
    /** Se ha pedido entrar y aún no se sabe cómo ha quedado: aunque falle, puede haber llegado. */
    private var sinConfirmar = false
    /** Comprobándolo antes de cerrar. */
    private var saliendo = false
    private val soloNormas by lazy { intent.getBooleanExtra(EXTRA_SOLO_NORMAS, false) }

    private val btnSeguir by lazy { findViewById<MaterialButton>(R.id.btnSeguir) }
    private val etUsuario by lazy { findViewById<TextInputEditText>(R.id.etUsuario) }
    private val switchPublica by lazy { findViewById<MaterialSwitch>(R.id.switchPublica) }
    private lateinit var campoUsuario: CampoUsuario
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
        campoUsuario = CampoUsuario(
            this, findViewById(R.id.tilUsuario), etUsuario, findViewById(R.id.btnReintentarUsuario), alCambiar = ::pintarBoton
        )
        etUsuario.setOnEditorActionListener { _, _, _ -> seguir(); true }
        findViewById<View>(R.id.rowPublica).setOnClickListener { switchPublica.toggle() }
        // También al girar el móvil, que lo vuelve a poner como estaba
        switchPublica.setOnCheckedChangeListener { _, publica ->
            findViewById<TextView>(R.id.tvPublica).text = textoPrivacidad(publica)
        }
        listOf(cbEdad, cbNormas).forEach { it.setOnCheckedChangeListener { _, _ -> tvFaltaMarcar.isVisible = false } }
        btnSeguir.setOnClickListener { seguir() }

        if (soloNormas) {
            findViewById<TextView>(R.id.tvTituloNormas).text = "Las normas han cambiado"
            findViewById<TextView>(R.id.tvTextoNormas).text =
                "Ahora las rutas nuevas se publican al guardarlas, si no eliges «Solo yo». Léelas y acéptalas para seguir en la comunidad."
            cbEdad.isVisible = false
        }
        ir(savedInstanceState?.getInt(PASO)?.let { Paso.entries[it] } ?: if (soloNormas) Paso.NORMAS else Paso.QUE_ES)

        sinConfirmar = savedInstanceState?.getBoolean(SIN_CONFIRMAR) == true
        if (sinConfirmar && savedInstanceState?.getBoolean(ENVIANDO) == true) { // se giró a medias: la respuesta ya no llega aquí
            comprobarSiEntro(alFallar = { dejarDeEnviar("No se ha podido comprobar si has entrado. Inténtalo de nuevo.") }) { dejarDeEnviar() }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(PASO, paso.ordinal)
        outState.putBoolean(ENVIANDO, enviando)
        outState.putBoolean(SIN_CONFIRMAR, sinConfirmar)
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
        btnSeguir.isEnabled = !enviando && (paso != Paso.NOMBRE || campoUsuario.libre)
        btnSeguir.text = when {
            saliendo -> "Comprobando…"
            enviando && soloNormas -> "Guardando…"
            enviando -> "Entrando…"
            soloNormas -> "Aceptar las normas"
            else -> paso.boton
        }
    }

    private fun seguir() {
        when (paso) {
            Paso.QUE_ES -> ir(Paso.NOMBRE)
            Paso.NOMBRE -> if (campoUsuario.libre) { // el teclado también llama aquí, con el botón apagado
                getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(etUsuario.windowToken, 0)
                ir(Paso.NORMAS)
            }
            Paso.NORMAS -> if (cbNormas.isChecked && (soloNormas || cbEdad.isChecked)) enviar() else {
                tvFaltaMarcar.text = if (soloNormas) "Marca la casilla para seguir" else "Marca las dos casillas para entrar"
                tvFaltaMarcar.isVisible = true
            }
            Paso.CASA -> marcarCasa.launch(SitioOcultoActivity.intent(this, primero = true))
        }
    }

    private fun enviar() {
        enviando = true
        sinConfirmar = !soloNormas
        pintarBoton()
        val llamada = if (soloNormas) RetrofitClient.comunidad.aceptarNormas(Normas(Comunidad.VERSION_NORMAS))
        else RetrofitClient.comunidad.entrar(
            Entrada(campoUsuario.nombre, mayorDe16 = cbEdad.isChecked, normas = Comunidad.VERSION_NORMAS, publica = switchPublica.isChecked)
        )
        llamada.responder(this, alFallar = { motivo ->
            if (!soloNormas && esDelNombreUsuario(motivo)) {
                dejarDeEnviar()
                ir(Paso.NOMBRE)
                campoUsuario.rechazar(motivo)
            } else {
                dejarDeEnviar(motivo)
            }
        }) { estado ->
            when {
                soloNormas -> {
                    estado?.let { Comunidad.guardar(this, it) }
                    terminar()
                }
                estado != null -> yaDentro(estado)
                else -> irACasa()
            }
        }
    }

    private fun dejarDeEnviar(aviso: String? = null) {
        enviando = false
        pintarBoton()
        aviso?.let { Snackbar.make(btnSeguir, it, Snackbar.LENGTH_LONG).setAnchorView(btnSeguir).show() }
    }

    /** Se envió, pero no se sabe si llegó a entrar ni con qué datos. */
    private fun comprobarSiEntro(alFallar: () -> Unit, alNoEstar: () -> Unit) {
        enviando = true
        pintarBoton()
        RetrofitClient.comunidad.estado().responder(this, alFallar = { alFallar() }) { estado ->
            when {
                estado == null -> alFallar()
                estado.dentro -> yaDentro(estado)
                else -> alNoEstar()
            }
        }
    }

    private fun yaDentro(estado: Estado) {
        Comunidad.guardar(this, estado)
        saliendo = false
        pintarBoton()
        // Al salir puede haber un nombre a medio escribir: ese no se manda
        val nombre = campoUsuario.nombre.takeIf { paso == Paso.NORMAS || campoUsuario.libre }
        corregir(estado, estado.correcciones(nombre, switchPublica.isChecked))
    }

    /** No sigue sin arreglarlo o decirlo: podría quedarse pública, o con otro nombre, sin saberlo. */
    private fun corregir(estado: Estado, faltan: List<Correccion>) {
        val falta = faltan.firstOrNull() ?: return irACasa()
        val publica = switchPublica.isChecked
        val llamada = when (falta) {
            Correccion.PRIVACIDAD -> RetrofitClient.comunidad.cambiarPrivacidad(Privacidad(publica))
            Correccion.NOMBRE -> RetrofitClient.comunidad.cambiarNombre(NombreUsuario(campoUsuario.nombre))
        }
        llamada.responder(this, alFallar = { motivo ->
            val (titulo, donde) = when (falta) {
                Correccion.PRIVACIDAD ->
                    "Tu cuenta puede seguir siendo ${if (publica) "privada" else "pública"}" to "Ajustes › Comunidad"
                Correccion.NOMBRE -> "Tu nombre de usuario puede seguir siendo @${estado.nombreUsuario}" to "Editar perfil"
            }
            MaterialAlertDialogBuilder(this)
                .setTitle(titulo)
                .setMessage("Ya estás en la comunidad, pero no se ha podido confirmar el cambio. $motivo También puedes hacerlo en $donde.")
                .setNegativeButton("Dejarlo así") { _, _ -> corregir(estado, faltan.drop(1)) }
                .setPositiveButton("Reintentar") { _, _ -> corregir(estado, faltan) }
                .setCancelable(false)
                .show()
        }) { nuevo ->
            nuevo?.let { Comunidad.guardar(this, it) }
            corregir(nuevo ?: estado, faltan.drop(1))
        }
    }

    private fun irACasa() {
        enviando = false
        sinConfirmar = false
        ir(Paso.CASA)
    }

    private fun volver() {
        when {
            saliendo -> salirSinSaber()
            enviando -> return
            paso == Paso.CASA -> terminar()
            paso == Paso.QUE_ES || soloNormas -> if (sinConfirmar) comprobarYSalir() else finish()
            else -> ir(Paso.entries[paso.ordinal - 1])
        }
    }

    /** Si resulta que ya está dentro no se cierra: se corrige lo que haga falta y se le enseña. */
    private fun comprobarYSalir() {
        saliendo = true
        btnSeguir.postDelayed({ if (saliendo && !isFinishing && !isDestroyed) salirSinSaber() }, ESPERA_AL_SALIR_MS)
        comprobarSiEntro(alFallar = ::salirSinSaber, alNoEstar = ::finish)
    }

    private fun salirSinSaber() {
        Toast.makeText(
            applicationContext, "No se ha podido comprobar si has entrado. Míralo en Ajustes › Comunidad.", Toast.LENGTH_LONG
        ).show()
        finish()
    }

    private fun terminar() {
        setResult(RESULT_OK)
        finish()
    }
}

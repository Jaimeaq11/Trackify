package com.example.trackifyandroidstudio

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.snackbar.Snackbar

/**
 * Ajustes › Comunidad: cuenta pública o privada, quién ve las rutas nuevas, sitios ocultos, personas bloqueadas y salir. Quien aún no está dentro pasa antes
 * por EntrarComunidadActivity.
 */
class AjustesComunidadActivity : AppCompatActivity() {

    private lateinit var rootView: View
    private lateinit var esqueleto: Esqueleto
    private lateinit var switchPublica: MaterialSwitch
    private var ocupada = false

    private val entrar = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) cargar() else finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ajustes_comunidad)
        rootView = findViewById(R.id.rootAjustesComunidad)
        esqueleto = findViewById(R.id.esqueletoComunidad)
        prepararPantalla(findViewById(R.id.contenidoPantalla))
        switchPublica = findViewById(R.id.switchPublica)
        switchPublica.isSaveEnabled = false // manda lo que diga el servidor

        findViewById<View>(R.id.rowPublica).setOnClickListener { if (switchPublica.isChecked) cambiar(false) else confirmarPublica() }
        findViewById<View>(R.id.rowVisibilidad).setOnClickListener { elegirVisibilidad() }
        findViewById<View>(R.id.rowSitios).setOnClickListener { startActivity(Intent(this, SitiosOcultosActivity::class.java)) }
        findViewById<View>(R.id.rowBloqueados).setOnClickListener { HojaBloqueados(this).abrir() }
        findViewById<View>(R.id.rowSalir).setOnClickListener { confirmarSalir() }
        cargar()
    }

    private fun cargar() {
        findViewById<View>(R.id.vacioComunidad).isVisible = false
        findViewById<View>(R.id.opcionesComunidad).isVisible = false
        esqueleto.mostrar()
        RetrofitClient.comunidad.estado().responder(this, alFallar = { motivo ->
            esqueleto.ocultar()
            findViewById<View>(R.id.vacioComunidad)
                .pintarEstado(R.drawable.ic_cloud_off, "No se pudo cargar", motivo, "Reintentar", ::cargar)
        }) { estado ->
            esqueleto.ocultar()
            if (estado == null) return@responder
            Comunidad.guardar(this, estado)
            if (estado.activo || estado.suspendido) pintar(estado) else entrar.launch(EntrarComunidadActivity.intent(this, estado))
        }
    }

    private fun pintar(estado: Estado) {
        findViewById<View>(R.id.opcionesComunidad).isVisible = true
        findViewById<View>(R.id.tvSuspendida).isVisible = estado.suspendido
        findViewById<View>(R.id.tarjetaComunidad).isVisible = !estado.suspendido
        findViewById<View>(R.id.tarjetaSalir).isVisible = estado.dentro
        findViewById<TextView>(R.id.tvUsuarioComunidad).apply {
            text = estado.nombreUsuario?.let { "@$it" }
            isVisible = estado.nombreUsuario != null
        }
        pintarPublica(estado.publica)
    }

    // ---------- Cuenta pública o privada ----------

    private fun pintarPublica(publica: Boolean) {
        switchPublica.isChecked = publica
        findViewById<TextView>(R.id.tvPublica).text = textoPrivacidad(publica)
        pintarVisibilidad() // "Todos" o "Seguidores" depende de esto
    }

    private fun confirmarPublica() {
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Hacer pública tu cuenta?")
            .setMessage(
                "Cualquiera que esté en la comunidad podrá seguirte sin que lo aceptes y ver todo lo que publiques, también lo que ya " +
                    "has publicado. Las solicitudes pendientes quedarán aceptadas."
            )
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Hacer pública") { _, _ -> cambiar(true) }
            .show()
    }

    private fun cambiar(publica: Boolean) {
        if (ocupada) return
        ocupada = true
        RetrofitClient.comunidad.cambiarPrivacidad(Privacidad(publica)).responder(this, alFallar = { motivo ->
            avisar(motivo)
            comprobarPrivacidad()
        }) { estado ->
            ocupada = false
            estado?.let { Comunidad.guardar(this, it) }
            pintarPublica(estado?.publica ?: publica)
            if (!publica) avisar("Cuenta privada. Tus seguidores actuales seguirán viendo tus rutas.")
        }
    }

    /** El cambio pudo llegar aunque la respuesta se perdiera. Si tampoco contesta ahora, se queda con lo último que se supo. */
    private fun comprobarPrivacidad() =
        RetrofitClient.comunidad.estado().responder(this, alFallar = { ocupada = false }) { estado ->
            ocupada = false
            if (estado == null) return@responder
            Comunidad.guardar(this, estado)
            pintarPublica(estado.publica)
        }

    // ---------- Las rutas nuevas ----------

    private fun pintarVisibilidad() {
        findViewById<TextView>(R.id.tvVisibilidadNuevas).text =
            Ajustes.visibilidadNuevas(this).texto(SessionManager(this).cuentaPublica())
    }

    /** Solo cambia con qué sale elegida la próxima: las guardadas se quedan como están. */
    private fun elegirVisibilidad() =
        HojaVisibilidad(this, Ajustes.visibilidadNuevas(this), SessionManager(this).cuentaPublica(), conEnlaceAAjustes = false) {
            Comunidad.elegirVisibilidadNuevas(applicationContext, it)
            pintarVisibilidad()
        }.abrir()

    // ---------- Salir ----------

    private fun confirmarSalir() {
        val esperando = RutasPendientes.lista(this).any { it.enMarcha && it.publicar }
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Salir de la comunidad?")
            .setMessage(
                "Se borran tus publicaciones, tus sitios ocultos, tus seguidores, a quién sigues y tus «me gusta». Tus rutas se quedan. " +
                    (if (esperando) "Las que esperan internet se subirán, pero sin publicar. " else "") +
                    "Esta acción no se puede deshacer."
            )
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Salir de la comunidad") { _, _ -> salir() }
            .show()
            .marcarDestructivo()
    }

    private fun salir() {
        if (ocupada) return
        ocupada = true
        RetrofitClient.comunidad.salir().responder(this, alFallar = { motivo ->
            ocupada = false
            avisar(motivo)
        }) {
            SessionManager(this).guardarEnComunidad(false)
            RutasPendientes.noPublicarNinguna(this)
            finish()
        }
    }

    private fun avisar(texto: String) = Snackbar.make(rootView, texto, Snackbar.LENGTH_LONG).show()
}

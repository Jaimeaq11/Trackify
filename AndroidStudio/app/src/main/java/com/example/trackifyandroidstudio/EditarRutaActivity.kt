package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.io.IOException

/**
 * Nombre, moto, descripción y, en la comunidad, quién la ve, de una ruta ya guardada. Devuelve la ruta actualizada en
 * [EXTRA_RUTA] y, si queda algo por hacer, lo que hay que decir en [RutaDetalleActivity.EXTRA_MENSAJE].
 */
class EditarRutaActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_RUTA = "extra_ruta"
        private const val CLAVE_MOTO = "moto"
        private const val CLAVE_ELEGIDA = "elegida"
        private const val CLAVE_ACTUAL = "actual"
        private const val CLAVE_DUDOSA = "dudosa"
        private const val CLAVE_GUARDANDO = "guardando"

        fun intent(context: Context, ruta: RutaResponse): Intent =
            Intent(context, EditarRutaActivity::class.java).putExtra(EXTRA_RUTA, ruta)
    }

    private lateinit var ruta: RutaResponse
    private lateinit var rootView: View
    private lateinit var tilNombre: TextInputLayout
    private lateinit var etNombre: TextInputEditText
    private lateinit var etDescripcion: TextInputEditText
    private lateinit var tilMoto: TextInputLayout
    private lateinit var acMoto: MaterialAutoCompleteTextView
    private lateinit var btnAnadirMoto: MaterialButton
    private lateinit var btnGuardar: MaterialButton

    private val token by lazy { "Bearer " + (SessionManager(this).obtenerToken() ?: "") }
    /** 0 = sin moto, como en la API. */
    private var motoElegida = 0L
    private var guardando = false

    /** Cómo está ahora y lo que ha elegido; null mientras no se sabe, y entonces no se toca. */
    private var actual: Visibilidad? = null
    private var elegida: Visibilidad? = null
    /** Se ha intentado cambiar y no se sabe cómo ha quedado: lo elegido hay que mandarlo aunque parezca lo mismo. */
    private var dudosa = false

    private val añadirMoto = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) cargarMotos(reciente = true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val recibida = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_RUTA, RutaResponse::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra(EXTRA_RUTA) as? RutaResponse
        }
        if (recibida == null) {
            finish()
            return
        }
        ruta = recibida
        motoElegida = savedInstanceState?.getLong(CLAVE_MOTO) ?: ruta.motoId ?: 0L
        setContentView(R.layout.activity_editar_ruta)

        rootView = findViewById(R.id.rootEditarRuta)
        tilNombre = findViewById(R.id.tilNombreEditar)
        etNombre = findViewById(R.id.etNombreEditar)
        etDescripcion = findViewById(R.id.etDescripcionEditar)
        tilMoto = findViewById(R.id.tilMotoEditar)
        acMoto = findViewById(R.id.acMotoEditar)
        btnAnadirMoto = findViewById(R.id.btnAnadirMotoEditar)
        btnGuardar = findViewById(R.id.btnGuardar)

        prepararFormulario(::cerrar)
        if (savedInstanceState == null) {
            etNombre.setText(ruta.nombre)
            etDescripcion.setText(ruta.descripcion.orEmpty())
        }
        btnGuardar.setOnClickListener { guardar() }
        btnAnadirMoto.setOnClickListener { añadirMoto.launch(Intent(this, MotoFormActivity::class.java)) }
        cargarMotos()

        @Suppress("DEPRECATION")
        savedInstanceState?.let {
            elegida = it.getSerializable(CLAVE_ELEGIDA) as? Visibilidad
            actual = it.getSerializable(CLAVE_ACTUAL) as? Visibilidad
            dudosa = it.getBoolean(CLAVE_DUDOSA)
        }
        findViewById<View>(R.id.zonaVisibilidad).clipToOutline = true
        findViewById<View>(R.id.filaVisibilidad).setOnClickListener { elegirVisibilidad() }
        if (elegida != null) pintarVisibilidad() else cargarVisibilidad()
    }

    /** Se ha girado mientras guardaba: la pantalla de antes ya no puede seguir, y repetirlo no cambia nada. */
    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState) // con los campos ya como estaban
        if (savedInstanceState?.getBoolean(CLAVE_GUARDANDO) == true) enviar(texto(etNombre), visibilidadNueva())
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(CLAVE_MOTO, motoElegida)
        outState.putSerializable(CLAVE_ELEGIDA, elegida)
        outState.putSerializable(CLAVE_ACTUAL, actual)
        outState.putBoolean(CLAVE_DUDOSA, dudosa)
        outState.putBoolean(CLAVE_GUARDANDO, guardando)
    }

    // ---------- Visibilidad ----------

    /** Como la moto: sin red no sale la fila, y entonces no se toca. */
    private fun cargarVisibilidad() {
        // Sin poder publicar (normas nuevas sin aceptar, suspendido) solo hace falta si hay algo que esconder
        val pendiente = RutasPendientes.almacen(this).subida(ruta.id, ruta.claveSubida)
        if (!SessionManager(this).enComunidad() && ruta.publicada != true && pendiente?.publicar != true) return
        RetrofitClient.comunidad.estaPublicada(ruta.id).responder(this, alFallar = {}) { publicada ->
            if (publicada == null || guardando) return@responder
            val ahora = RutasPendientes.almacen(this).subida(ruta.id, ruta.claveSubida)
            actual = visibilidadAlEditar(publicada, ahora, Ajustes.visibilidadNuevas(this))
            elegida = actual
            pintarVisibilidad()
        }
    }

    private fun pintarVisibilidad() {
        findViewById<View>(R.id.zonaVisibilidad).isVisible = true
        findViewById<TextView>(R.id.tvVisibilidad).text = elegida?.texto(SessionManager(this).cuentaPublica())
        findViewById<View>(R.id.tvRevisaFotos).isVisible =
            elegida?.publicar == true && actual?.publicar == false && !ruta.fotos.isNullOrEmpty()
    }

    private fun elegirVisibilidad() {
        if (guardando) return
        val sesion = SessionManager(this)
        HojaVisibilidad(
            this, elegida ?: return, sesion.cuentaPublica(), conEnlaceAAjustes = false, puedePublicar = sesion.enComunidad()
        ) {
            elegida = it
            pintarVisibilidad()
        }.abrir()
    }

    /** Lo que hay que cambiar, o null si se queda como está. */
    private fun visibilidadNueva(): Visibilidad? {
        val quiere = elegida ?: return null
        val esta = actual ?: return null
        return quiere.takeIf { dudosa || it.distintaDe(esta) }
    }

    // ---------- Moto ----------

    /** Sin red no sale el campo, y entonces la moto de la ruta no se toca. [reciente]: se elige la recién añadida. */
    private fun cargarMotos(reciente: Boolean = false) {
        RetrofitClient.api.obtenerMotos(token).enqueue(object : Callback<List<MotoResponse>> {
            override fun onResponse(call: Call<List<MotoResponse>>, response: Response<List<MotoResponse>>) {
                val motos = response.body()
                if (isFinishing || isDestroyed || !response.isSuccessful || motos == null) return
                SessionManager(this@EditarRutaActivity).guardarMotos(motos)
                ponerLaDelDispositivo(motos)
                if (reciente) motos.maxByOrNull { it.id }?.let { motoElegida = it.id }
                pintarMotos(motos)
            }

            override fun onFailure(call: Call<List<MotoResponse>>, t: Throwable) {}
        })
    }

    /** Va también al intent: al girar, no puede volver a tapar lo que se haya elegido. */
    private fun ponerLaDelDispositivo(motos: List<MotoResponse>) {
        val completa = ruta.conSuMoto(motos)
        if (completa === ruta) return
        ruta = completa
        intent.putExtra(EXTRA_RUTA, ruta)
        if (motoElegida == 0L) motoElegida = ruta.motoId ?: 0L
    }

    private fun pintarMotos(motos: List<MotoResponse>) {
        btnAnadirMoto.isVisible = motos.isEmpty()
        tilMoto.isVisible = motos.isNotEmpty()
        val opciones = listOf(0L to "Sin moto") + motos.map { it.id to it.nombre }
        acMoto.setSimpleItems(opciones.map { it.second }.toTypedArray())
        acMoto.setText((opciones.firstOrNull { it.first == motoElegida } ?: opciones.first()).second, false)
        acMoto.setOnItemClickListener { _, _, posicion, _ -> motoElegida = opciones[posicion].first }
    }

    private fun texto(campo: TextInputEditText) = campo.text?.toString()?.trim().orEmpty()

    private fun hayCambios() = texto(etNombre) != ruta.nombre ||
        texto(etDescripcion) != ruta.descripcion.orEmpty() || motoElegida != (ruta.motoId ?: 0L) || visibilidadNueva() != null

    private fun cerrar() {
        if (guardando) return
        if (hayCambios()) preguntarDescartarCambios() else finish()
    }

    private fun guardar() {
        val nombre = texto(etNombre)
        tilNombre.error = if (nombre.isEmpty()) "Ponle un nombre a la ruta" else null
        if (nombre.isEmpty() || guardando) return
        val nueva = visibilidadNueva()
        if (nueva?.publicar == false && actual?.publicar == true) confirmarDejarDePublicar { enviar(nombre, nueva) }
        else enviar(nombre, nueva)
    }

    private fun confirmarDejarDePublicar(alAceptar: () -> Unit) {
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Dejar de publicar esta ruta?")
            .setMessage("Los demás dejarán de verla y perderá sus «me gusta». Tú la sigues teniendo aquí.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Dejar de publicar") { _, _ -> alAceptar() }
            .show()
            .marcarDestructivo()
    }

    private fun enviar(nombre: String, nueva: Visibilidad?) {
        ocupar(true)
        if (nueva != null) dudosa = true
        // "Solo yo" se apunta antes que nada: lo que esté esperando internet podría publicarla mientras tanto
        var enCola = false
        if (nueva?.publicar == false) enCola = apuntarEnCola(nueva) ?: return
        // null = dejar la moto como está (no se han podido cargar)
        val moto = motoElegida.takeIf { tilMoto.isVisible || it != (ruta.motoId ?: 0L) }
        val sinGuardar = "No se pudieron guardar los cambios" + if (enCola) ", pero la ruta pasará a «Solo yo»" else ""
        RetrofitClient.api.actualizarRuta(token, ruta.id, ActualizarRutaRequest(nombre, texto(etDescripcion), moto))
            .enqueue(object : Callback<RutaResponse> {
                override fun onResponse(call: Call<RutaResponse>, response: Response<RutaResponse>) {
                    if (isFinishing || isDestroyed) return
                    val guardada = response.body()
                    if (!response.isSuccessful || guardada == null) {
                        fallo(sinGuardar)
                        return
                    }
                    ruta = guardada
                    if (nueva == null) {
                        cerrarCon(null)
                        return
                    }
                    devolver(null) // aunque falle lo que queda, esto ya está guardado
                    if (nueva.publicar) enCola = apuntarEnCola(nueva) ?: return
                    cambiarVisibilidad(nueva, enCola)
                }

                override fun onFailure(call: Call<RutaResponse>, t: Throwable) {
                    if (isFinishing || isDestroyed) return
                    fallo("$sinGuardar. Revisa tu conexión.")
                }
            })
    }

    /** Si la ruta tenía algo pendiente, que haga lo elegido ahora. False si no tenía nada; null si no se ha podido apuntar. */
    private fun apuntarEnCola(nueva: Visibilidad): Boolean? = try {
        val habia = RutasPendientes.almacen(this).cambiarSubida(ruta.id, ruta.claveSubida) { it.con(nueva) } != null
        if (habia) RutasPendientes.subir(this)
        habia
    } catch (_: IOException) {
        fallo("No se ha podido cambiar. Libera espacio en el móvil e inténtalo de nuevo.")
        null
    }

    private fun cambiarVisibilidad(nueva: Visibilidad, enCola: Boolean) {
        Comunidad.feedViejo = true
        if (nueva.publicar) mandar(RetrofitClient.comunidad.publicar(ruta.id, Publicar(nueva.ensenarInclinacion)), nueva, enCola)
        else mandar(RetrofitClient.comunidad.dejarDePublicar(ruta.id), nueva, enCola)
    }

    private fun <T> mandar(llamada: Call<T>, nueva: Visibilidad, enCola: Boolean) = llamada.enqueue(object : Callback<T> {
        override fun onResponse(call: Call<T>, response: Response<T>) {
            if (isFinishing || isDestroyed) return
            if (response.isSuccessful) {
                ruta = ruta.copy(publicada = nueva.publicar)
                cerrarCon(null)
            } else {
                val otraVez = Respuesta.de(response.code()) == Respuesta.Reintentar
                sinTerminar(response.mensajeError() ?: "Inténtalo de nuevo.", seHaraSola = enCola && otraVez)
            }
        }

        override fun onFailure(call: Call<T>, t: Throwable) {
            if (!isFinishing && !isDestroyed) sinTerminar(null, seHaraSola = enCola)
        }

        /** Sin [motivo] no ha llegado la respuesta: puede que el servidor lo haya hecho. */
        private fun sinTerminar(motivo: String?, seHaraSola: Boolean) = when {
            seHaraSola && nueva.publicar -> cerrarCon("Cambios guardados. Se publicará sola con internet.")
            seHaraSola -> cerrarCon("Cambios guardados. Los demás dejarán de verla cuando haya internet.")
            motivo == null && nueva.publicar -> fallo("Cambios guardados, pero no sabemos si se ha publicado. Revisa tu conexión y vuelve a guardar.")
            motivo == null -> fallo("Cambios guardados, pero no sabemos si se ha dejado de publicar. Revisa tu conexión y vuelve a guardar.")
            nueva.publicar -> fallo("Cambios guardados, pero no se ha podido publicar. $motivo")
            else -> fallo("Cambios guardados, pero no se ha podido dejar de publicar. $motivo")
        }
    })

    private fun devolver(mensaje: String?) = setResult(
        Activity.RESULT_OK, Intent().putExtra(EXTRA_RUTA, ruta).putExtra(RutaDetalleActivity.EXTRA_MENSAJE, mensaje)
    )

    private fun cerrarCon(mensaje: String?) {
        devolver(mensaje)
        finish()
    }

    private fun fallo(texto: String) {
        ocupar(false)
        Snackbar.make(rootView, texto, Snackbar.LENGTH_LONG).setAnchorView(btnGuardar).show()
    }

    private fun ocupar(si: Boolean) {
        guardando = si
        btnGuardar.isEnabled = !si
        btnGuardar.text = if (si) "Guardando…" else "Guardar cambios"
    }
}

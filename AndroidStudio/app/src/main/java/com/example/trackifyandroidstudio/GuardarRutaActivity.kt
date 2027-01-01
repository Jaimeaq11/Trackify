package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import coil.load
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.shape.ShapeAppearanceModel
import com.google.android.material.snackbar.Snackbar
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.io.IOException

/**
 * Se abre al pulsar Finalizar: resumen de la ruta y sus datos antes de guardarla. La ruta está
 * pausada y en disco, así que cerrar esta pantalla (o la app) no la pierde: se puede seguir grabando,
 * guardar más tarde o descartar. Si falla la subida, lo escrito se queda y se vuelve a intentar.
 * En la comunidad se elige también quién la verá, y con "Todos" o "Seguidores" se publica al guardarla.
 */
class GuardarRutaActivity : AppCompatActivity() {

    companion object {
        /** Mensaje que Grabar muestra al volver. */
        const val EXTRA_MENSAJE = "extra_mensaje"
        /** La ruta recién guardada, para poder abrirla desde ese mensaje. */
        const val EXTRA_RUTA = "extra_ruta"
        /** Si los demás ya la ven. Solo va con las guardadas: una descartada no lo lleva. */
        const val EXTRA_PUBLICADA = "extra_publicada"
        private const val MAX_FOTOS = 5
        private const val ESPERA_MAS_TARDE_MS = 10_000L
    }

    private lateinit var rootView: View
    private lateinit var etNombre: EditText
    private lateinit var etDescripcion: EditText
    private lateinit var filaMoto: View
    private lateinit var btnSeguir: MaterialButton
    private lateinit var filaFotos: View
    private lateinit var btnGuardar: MaterialButton
    private lateinit var btnDescartar: MaterialButton
    private lateinit var scrollFotos: View
    private lateinit var contenedorFotos: LinearLayout
    private lateinit var filaVisibilidad: View

    private val token by lazy { "Bearer " + (SessionManager(this).obtenerToken() ?: "") }
    private val nombrePropuesto by lazy { "Ruta del ${Formato.fecha(GrabacionRuta.horario.fecha)}" }

    /** Se guarda aparte: si el servidor cierra la sesión a mitad, lo que falte por subir sigue siendo suyo. */
    private val email by lazy { SessionManager(this).obtenerEmail() }

    /** Lo que enseña la fila, que es justo lo que se hace al guardar. Sin fila, no se publica. */
    private var visibilidad = Visibilidad(publicar = false, ensenarInclinacion = false)

    private var motoElegida: Long? = null
    /** Con el móvil hay que saber a qué moto va la ruta; con el dispositivo lo sabe el servidor por su serie. */
    private var fotos: List<Uri> = emptyList()
    /** De pulsar Guardar a cerrar la pantalla: ruta y fotos subiéndose. */
    private var ocupada = false
    private var tecladoAbierto = false
    private val handler = Handler(Looper.getMainLooper())
    private var masTarde = Runnable {}
    private val espera by lazy { DialogoEspera(this, R.drawable.ic_routes, conOndas = false) }

    private val elegirUnaFoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        añadirFotos(listOfNotNull(it))
    }
    private val elegirVariasFotos =
        registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_FOTOS)) { añadirFotos(it) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapaRutaHelper.inicializar(this) // antes de inflar el MapView
        GrabacionRuta.inicializar(this)
        if (GrabacionRuta.grabando) GrabacionRuta.pausar()
        // Ya se guardó o se descartó, o la está guardando la pantalla de antes y esta la ha sustituido
        if (!GrabacionRuta.pendiente || GrabacionRuta.subiendo) {
            finish()
            return
        }
        setContentView(R.layout.activity_guardar_ruta)

        rootView = findViewById(R.id.rootGuardar)
        etNombre = findViewById(R.id.etNombreRuta)
        etDescripcion = findViewById(R.id.etDescripcionRuta)
        filaMoto = findViewById(R.id.filaMoto)
        btnSeguir = findViewById(R.id.btnSeguirGrabando)
        filaFotos = findViewById(R.id.filaFotos)
        btnGuardar = findViewById(R.id.btnGuardarRuta)
        btnDescartar = findViewById(R.id.btnDescartarRuta)
        scrollFotos = findViewById(R.id.scrollFotosGuardar)
        contenedorFotos = findViewById(R.id.contenedorFotosGuardar)
        filaVisibilidad = findViewById(R.id.filaVisibilidad)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.contenidoGuardar)) { view, insets ->
            val margen = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            view.updatePadding(top = margen.top, bottom = margen.bottom)
            insets
        }
        // Al cerrar el teclado se deja de escribir. Se mira al cambiar el alto: a los márgenes de arriba no llega
        // el aviso, porque es la ventana la que se encoge. Después de colocarlo todo, para poder esconder el campo
        rootView.addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
            val abierto = ViewCompat.getRootWindowInsets(view)?.isVisible(WindowInsetsCompat.Type.ime()) == true
            if (tecladoAbierto && !abierto) view.post { currentFocus?.clearFocus() }
            tecladoAbierto = abierto
        }

        btnSeguir.setOnClickListener { seguirGrabando() }
        filaFotos.setOnClickListener { elegirFotos() }
        filaVisibilidad.setOnClickListener { elegirVisibilidad() }
        findViewById<View>(R.id.filaDescripcion).setOnClickListener {
            editarDescripcion(true)
            escribirEn(etDescripcion)
            etDescripcion.setSelection(etDescripcion.length())
        }
        etDescripcion.setOnFocusChangeListener { _, conFoco -> if (!conFoco) editarDescripcion(false) }
        findViewById<View>(R.id.btnEditarNombre).setOnClickListener { escribirEn(etNombre) }
        // Un nombre largo pasa a otra línea en vez de cortarse, y el teclado sigue teniendo "Hecho"
        etNombre.setHorizontallyScrolling(false)
        etNombre.maxLines = 3
        btnGuardar.setOnClickListener { guardar() }
        btnDescartar.setOnClickListener { confirmarDescartar() }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!ocupada) seguirGrabando()
            }
        })

        if (savedInstanceState == null) etNombre.setText(nombrePropuesto)
        mostrarResumen()
        prepararMoto()
        // Pudo hacerse pública o privada desde otro móvil: que ponga quién la va a ver de verdad
        Comunidad.sincronizar(this) { if (!ocupada) pintarVisibilidad() }
    }

    /** Al volver de Ajustes puede haber cambiado lo que sale por defecto, o la cuenta. */
    override fun onResume() {
        super.onResume()
        if (!ocupada) pintarVisibilidad()
    }

    /** Si se había escrito una descripción, su fila la enseña. */
    override fun onRestoreInstanceState(savedInstanceState: Bundle) {
        super.onRestoreInstanceState(savedInstanceState)
        editarDescripcion(false)
    }

    /** Se salga como se salga: si no, el teclado se quedaba abierto encima de Grabar. */
    override fun finish() {
        cerrarTeclado()
        super.finish()
    }

    override fun onDestroy() {
        handler.removeCallbacks(masTarde)
        if (ocupada) espera.cerrar()
        super.onDestroy()
    }

    // ---------- Resumen ----------

    private fun mostrarResumen() {
        val todos = GrabacionRuta.listaPuntos.map { PuntoResponse(it.latitud, it.longitud, it.velocidad, it.inclinacion, it.lado) }
        val puntos = MapaRutaHelper.puntosValidos(todos)
        findViewById<View>(R.id.tarjetaMapa).isVisible = puntos.size > 1
        if (puntos.size > 1) {
            // Van todos los puntos: los que no tienen GPS marcan los cortes. El margen deja libre el texto de los autores
            MapaRuta(findViewById(R.id.mapaGuardar), this, interactivo = false).pintarTrazada(todos, margenDp = 38)
        }
        val total = Formato.totalConParadas(GrabacionRuta.segundos, GrabacionRuta.segundosTotales)
        pintarCifras(
            listOf(R.id.cifra1, R.id.cifra2, R.id.cifra3).map { findViewById(it) },
            listOf(
                "Distancia" to Formato.distancia(GrabacionRuta.distanciaKm()),
                "En marcha" to Formato.duracionCorta(GrabacionRuta.segundos),
                if (total != null) "Total" to total else "Inclinación" to Formato.maxima(inclinacionMaxima())
            )
        )
    }

    /** Que la máxima nunca salga menor que la de un lado (los lados ven todos los datos). */
    private fun inclinacionMaxima() = maxOf(
        GrabacionRuta.listaPuntos.maxOfOrNull { it.inclinacion } ?: 0.0,
        GrabacionRuta.maximos.izquierda,
        GrabacionRuta.maximos.derecha
    )

    // ---------- Escribir ----------

    /** El campo solo está mientras se escribe; después, la fila enseña lo escrito y se toca para cambiarlo. */
    private fun editarDescripcion(editando: Boolean) {
        findViewById<View>(R.id.filaDescripcion).isVisible = !editando
        findViewById<View>(R.id.tilDescripcionRuta).isVisible = editando
        findViewById<TextView>(R.id.tvFilaDescripcion).text =
            etDescripcion.text?.trim()?.ifEmpty { null } ?: "Añadir descripción"
    }

    private fun escribirEn(campo: EditText) {
        campo.requestFocus()
        WindowCompat.getInsetsController(window, campo).show(WindowInsetsCompat.Type.ime())
    }

    private fun cerrarTeclado() {
        val campo = currentFocus ?: return
        WindowCompat.getInsetsController(window, campo).hide(WindowInsetsCompat.Type.ime())
        campo.clearFocus()
    }

    // ---------- Moto ----------

    private fun prepararMoto() {
        if (GrabacionRuta.origen != Origen.MOVIL) return
        // Las guardadas en el móvil valen ya, sin esperar al servidor; si contesta, se ponen al día
        SessionManager(this).obtenerMotosConNombre()?.let { elegirMoto(it) }
        RetrofitClient.api.obtenerMotos(token).enqueue(object : Callback<List<MotoResponse>> {
            override fun onResponse(call: Call<List<MotoResponse>>, response: Response<List<MotoResponse>>) {
                val motos = response.body() ?: return
                SessionManager(applicationContext).guardarMotos(motos)
                // Con la ruta ya guardándose o la fila a la vista (puede haber elegido) no se toca nada
                if (isFinishing || isDestroyed || ocupada || filaMoto.isVisible) return
                elegirMoto(motos.map { it.id to it.nombre.ifBlank { "${it.marca} ${it.modelo}" } })
            }

            override fun onFailure(call: Call<List<MotoResponse>>, t: Throwable) = Unit
        })
    }

    private fun elegirMoto(motos: List<Pair<Long, String>>) {
        when (val decision = EleccionFuente.motoAlGuardar(motos.map { it.first }, SessionManager(this).obtenerUltimaMotoMovil())) {
            is MotoAlGuardar.Directa -> motoElegida = decision.id
            MotoAlGuardar.Ninguna -> motoElegida = null
            is MotoAlGuardar.Elegir -> {
                ponerMoto(motos.firstOrNull { it.first == decision.preseleccion } ?: motos.first())
                filaMoto.setOnClickListener { preguntarMoto(motos) }
                filaMoto.isVisible = true
                findViewById<View>(R.id.lineaMoto).isVisible = true
            }
        }
    }

    private fun ponerMoto(moto: Pair<Long, String>) {
        motoElegida = moto.first
        findViewById<TextView>(R.id.tvMotoElegida).text = moto.second
    }

    private fun preguntarMoto(motos: List<Pair<Long, String>>) {
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Con qué moto la has hecho?")
            .setSingleChoiceItems(motos.map { it.second }.toTypedArray(), motos.indexOfFirst { it.first == motoElegida }) { dialogo, i ->
                ponerMoto(motos[i])
                dialogo.dismiss()
            }
            .show()
    }

    // ---------- Fotos ----------

    private fun elegirFotos() {
        val huecos = MAX_FOTOS - fotos.size
        val soloImagenes = ActivityResultContracts.PickVisualMedia.ImageOnly
        // El selector múltiple de Android exige un máximo de 2 o más
        if (huecos > 1) elegirVariasFotos.launch(PickVisualMediaRequest(soloImagenes, maxItems = huecos))
        else if (huecos == 1) elegirUnaFoto.launch(PickVisualMediaRequest(soloImagenes))
    }

    private fun añadirFotos(nuevas: List<Uri>) {
        if (nuevas.isEmpty() || !::contenedorFotos.isInitialized) return
        val todas = (fotos + nuevas).distinct()
        if (todas.size > MAX_FOTOS) avisar("Solo caben $MAX_FOTOS fotos por ruta: se han añadido las primeras")
        fotos = todas.take(MAX_FOTOS)
        pintarFotos()
    }

    private fun pintarFotos() {
        val dp = resources.displayMetrics.density
        val lado = (88 * dp).toInt()
        contenedorFotos.removeAllViews()
        fotos.forEachIndexed { i, uri ->
            contenedorFotos.addView(ShapeableImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(lado, lado).apply { marginEnd = (8 * dp).toInt() }
                shapeAppearanceModel = ShapeAppearanceModel.builder().setAllCornerSizes(16 * dp).build()
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = "Foto ${i + 1} de ${fotos.size}. Tocar para quitarla"
                setOnClickListener { if (!ocupada) preguntarQuitarFoto(uri) }
                load(uri) { size(lado) }
            })
        }
        scrollFotos.isVisible = fotos.isNotEmpty()
        filaFotos.isEnabled = fotos.size < MAX_FOTOS && !ocupada
        findViewById<TextView>(R.id.tvFilaFotos).text = when (fotos.size) {
            0 -> "Añadir fotos"
            MAX_FOTOS -> "Máximo de $MAX_FOTOS fotos"
            else -> "Añadir más fotos"
        }
        pintarAvisoFotos()
    }

    private fun preguntarQuitarFoto(uri: Uri) {
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Quitar esta foto de la ruta?")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Quitar foto") { _, _ ->
                fotos = fotos - uri
                pintarFotos()
            }
            .show()
    }

    // ---------- Visibilidad ----------

    private fun pintarVisibilidad() {
        val sesion = SessionManager(this)
        val dentro = sesion.enComunidad()
        visibilidad = visibilidadAlGuardar(
            dentro, GrabacionRuta.visibilidad, Ajustes.visibilidadNuevas(this), esDeLaCuenta = GrabacionRuta.cuenta == email
        )
        filaVisibilidad.isVisible = dentro
        findViewById<View>(R.id.lineaVisibilidad).isVisible = dentro
        findViewById<TextView>(R.id.tvVisibilidad).text = visibilidad.texto(sesion.cuentaPublica())
        pintarAvisoFotos()
    }

    private fun pintarAvisoFotos() {
        findViewById<View>(R.id.tvRevisaFotos).isVisible = fotos.isNotEmpty() && visibilidad.publicar
    }

    private fun elegirVisibilidad() =
        HojaVisibilidad(this, visibilidad, SessionManager(this).cuentaPublica(), conEnlaceAAjustes = true) {
            GrabacionRuta.elegirVisibilidad(it)
            pintarVisibilidad()
        }.abrir()

    // ---------- Guardar, seguir o descartar ----------

    private fun seguirGrabando() {
        GrabacionRuta.reanudar()
        finish()
    }

    private fun confirmarDescartar() {
        confirmarDescartarRuta(this) {
            GrabacionRuta.terminar()
            setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_MENSAJE, "Ruta descartada"))
            finish()
        }
    }

    private fun guardar() {
        if (ocupada || GrabacionRuta.subiendo) return
        ocupar()
        subirRuta()
    }

    private fun subirRuta() {
        GrabacionRuta.subiendo = true
        val horario = GrabacionRuta.horario
        val puntos = GrabacionRuta.listaPuntos
        // Con el dispositivo, la moto la pone el servidor: es la que lo lleva
        val moto = motoElegida.takeIf { GrabacionRuta.origen == Origen.MOVIL }
        val ruta = NuevaRutaRequest(
            nombre = etNombre.text?.toString()?.trim().orEmpty().ifEmpty { nombrePropuesto },
            descripcion = etDescripcion.text?.toString()?.trim().orEmpty(),
            fecha = horario.fecha,
            horaInicio = horario.horaInicio,
            horaFin = horario.horaFin,
            distanciaKm = GrabacionRuta.calcularDistanciaKm(puntos),
            duracionSegundos = GrabacionRuta.segundos,
            duracionTotalSegundos = GrabacionRuta.segundosTotales,
            velocidadMaxima = puntos.maxOfOrNull { it.velocidad } ?: 0.0,
            inclinacionMaxima = inclinacionMaxima(),
            inclinacionMaxIzquierda = GrabacionRuta.maximos.izquierda,
            inclinacionMaxDerecha = GrabacionRuta.maximos.derecha,
            origen = (GrabacionRuta.origen ?: Origen.DISPOSITIVO).name,
            puntos = puntos,
            dispositivoSerie = serieDeLaRuta(GrabacionRuta.origen, GrabacionRuta.serie, ConexionBle.serieConectada),
            motoId = moto,
            claveSubida = GrabacionRuta.claveDeSubida(email)
        )
        val sesion = SessionManager(applicationContext)
        moto?.let { sesion.guardarUltimaMotoMovil(it) }
        val subida = RetrofitClient.api.guardarRuta(token, ruta)
        ofrecerMasTarde("Guardando ruta", subida)
        subida.enqueue(object : Callback<Long> {
            override fun onResponse(call: Call<Long>, response: Response<Long>) {
                val id = response.body()
                if (response.isSuccessful && id != null) {
                    // Ya está en el servidor: se borra del móvil aunque esta pantalla ya no exista. Antes se apunta lo que falta
                    handler.removeCallbacks(masTarde)
                    val pantalla = this@GuardarRutaActivity
                    RutasPendientes.apuntar(pantalla, ruta, email, id, visibilidad)
                    GrabacionRuta.subiendo = false
                    GrabacionRuta.terminar()
                    if (!isFinishing && !isDestroyed) espera.esperando("Guardando ruta")
                    RutasPendientes.prepararFotos(pantalla, ruta.claveSubida.orEmpty(), fotos) { subirFotos(ruta, id, ilegibles = it) }
                } else if (Respuesta.de(response.code()) == Respuesta.Rechazada) {
                    GrabacionRuta.subiendo = false
                    fallo("El servidor no ha aceptado la ruta. No se pierde: sigue en el móvil.")
                } else dejarParaLuego(ruta)
            }

            override fun onFailure(call: Call<Long>, t: Throwable) = dejarParaLuego(ruta)
        })
    }

    /** Sin conexión: la ruta queda en el móvil, se sube sola cuando vuelva, y ya se puede empezar otra. */
    private fun dejarParaLuego(ruta: NuevaRutaRequest) {
        handler.removeCallbacks(masTarde)
        RutasPendientes.guardar(this, ruta, fotos, visibilidad, email) { ilegibles ->
            GrabacionRuta.subiendo = false
            if (ilegibles == null) {
                fallo("No se pudo guardar la ruta. Comprueba que queda espacio en el móvil.")
                return@guardar
            }
            GrabacionRuta.terminar()
            cerrarCon(textoGuardadaEnElMovil(visibilidad.publicar) + avisoIlegibles(ilegibles))
        }
    }

    private fun avisoIlegibles(cuantas: Int) = when (cuantas) {
        0 -> ""
        1 -> " No se pudo leer 1 foto."
        else -> " No se pudieron leer $cuantas fotos."
    }

    private fun fallo(texto: String) {
        if (isFinishing || isDestroyed) return
        desocupar()
        avisar(texto)
    }

    /** Con mala cobertura puede tardar minutos: a los 10 s se puede dejar para luego y seguir. */
    private fun ofrecerMasTarde(
        titulo: String,
        llamada: Call<*>,
        texto: String = "Está tardando más de lo normal. Puedes dejarla en el móvil y se subirá más tarde."
    ) {
        handler.removeCallbacks(masTarde)
        espera.esperando(titulo)
        masTarde = Runnable {
            espera.esperando(
                titulo, texto,
                secundario = DialogoEspera.Boton("Subir más tarde") { llamada.cancel() }
            )
        }
        handler.postDelayed(masTarde, ESPERA_MAS_TARDE_MS)
    }

    /** La ruta ya está guardada. Si falla una foto por la conexión, esa y las que quedan se suben solas después. */
    private fun subirFotos(ruta: NuevaRutaRequest, id: Long, ilegibles: Int) {
        handler.removeCallbacks(masTarde)
        if (isFinishing || isDestroyed) { // Android ha cerrado la pantalla: lo que falte, por detrás
            dejarElResto(ruta, id)
            return
        }
        val almacen = RutasPendientes.almacen(this)
        val clave = ruta.claveSubida.orEmpty()
        val quedan = almacen.fotos(clave)
        val foto = quedan.firstOrNull()
        if (foto == null) {
            if (visibilidad.publicar) publicar(ruta, id, ilegibles)
            else {
                RutasPendientes.acabar(this, clave, almacen.pendiente(clave))
                cerrarCon("Ruta guardada".conAviso(ilegibles), ruta.guardadaComo(id, publicada = false))
            }
            return
        }
        val total = fotos.size - ilegibles
        val titulo = if (total == 1) "Subiendo foto" else "Subiendo foto ${total - quedan.size + 1} de $total"
        val subida = RetrofitClient.api.subirFotoRuta(token, id, SubidaFotos.parte(foto))
        ofrecerMasTarde(titulo, subida)
        subida.enqueue(object : Callback<FotoRutaResponse> {
            override fun onResponse(call: Call<FotoRutaResponse>, response: Response<FotoRutaResponse>) {
                if (!response.isSuccessful) {
                    dejarElResto(ruta, id)
                    return
                }
                try {
                    almacen.fotoSubida(clave, foto)
                } catch (_: IOException) {
                    dejarElResto(ruta, id) // sin espacio para apuntarla: la cola lo comprueba con el servidor
                    return
                }
                subirFotos(ruta, id, ilegibles)
            }

            override fun onFailure(call: Call<FotoRutaResponse>, t: Throwable) = dejarElResto(ruta, id)
        })
    }

    /** Lo último, con las fotos ya subidas: así se ve entera desde el principio. */
    private fun publicar(ruta: NuevaRutaRequest, id: Long, ilegibles: Int) {
        val clave = ruta.claveSubida.orEmpty()
        val hecha = RutasPendientes.almacen(this).pendiente(clave)
        val llamada = RetrofitClient.comunidad.publicar(id, Publicar(visibilidad.ensenarInclinacion))
        ofrecerMasTarde("Publicando ruta", llamada, "Está tardando más de lo normal. La ruta ya está guardada y se puede publicar más tarde.")
        llamada.enqueue(object : Callback<PublicacionVista> {
            override fun onResponse(call: Call<PublicacionVista>, response: Response<PublicacionVista>) {
                handler.removeCallbacks(masTarde)
                if (response.isSuccessful) {
                    Comunidad.feedViejo = true
                    RutasPendientes.acabar(this@GuardarRutaActivity, clave, hecha)
                    cerrarCon("Ruta publicada".conAviso(ilegibles), ruta.guardadaComo(id, publicada = true))
                } else if (Respuesta.de(response.code()) == Respuesta.Rechazada) {
                    RutasPendientes.acabar(this@GuardarRutaActivity, clave, hecha)
                    cerrarCon(
                        "Ruta guardada, pero no publicada: solo la ves tú.".conAviso(ilegibles), ruta.guardadaComo(id, publicada = false)
                    )
                } else dejarElResto(ruta, id)
            }

            override fun onFailure(call: Call<PublicacionVista>, t: Throwable) = dejarElResto(ruta, id)
        })
    }

    /** La ruta ya está en el servidor: las fotos que faltan y publicarla se hacen solas cuando se pueda. */
    private fun dejarElResto(ruta: NuevaRutaRequest, id: Long) {
        handler.removeCallbacks(masTarde)
        val almacen = RutasPendientes.almacen(this)
        val clave = ruta.claveSubida.orEmpty()
        val faltanFotos = almacen.fotos(clave).isNotEmpty()
        val apuntada = almacen.pendiente(clave) != null
        if (!apuntada) almacen.borrar(clave) // sin ficha, nadie subiría ya sus fotos
        val mensaje = when {
            apuntada -> textoPorTerminar(faltanFotos, visibilidad.publicar)
            // Puede que llegara a publicarse y se perdiera la respuesta: no se puede decir que no
            visibilidad.publicar -> "Ruta guardada, pero no se ha podido terminar de publicar. Míralo en Editar ruta."
            else -> "Ruta guardada, pero faltan fotos por subir"
        }
        RutasPendientes.dejarSeguir(this, clave)
        cerrarCon(mensaje, ruta.guardadaComo(id, publicada = false))
    }

    private fun String.conAviso(ilegibles: Int) = if (ilegibles == 0) this else removeSuffix(".") + "." + avisoIlegibles(ilegibles)

    /** Con la ruta guardada. Sin [ruta], aún no está en el servidor y no se puede abrir. */
    private fun cerrarCon(mensaje: String, ruta: RutaResponse? = null) {
        if (isFinishing || isDestroyed) return
        setResult(
            Activity.RESULT_OK,
            Intent().putExtra(EXTRA_MENSAJE, mensaje).putExtra(EXTRA_RUTA, ruta).putExtra(EXTRA_PUBLICADA, ruta?.publicada == true)
        )
        finish()
    }

    private fun ocupar() {
        ocupada = true
        cerrarTeclado()
        espera.esperando("Guardando ruta")
        activarBotones(false)
    }

    private fun desocupar() {
        ocupada = false
        espera.cerrar()
        activarBotones(true)
        filaFotos.isEnabled = fotos.size < MAX_FOTOS
    }

    private fun activarBotones(activos: Boolean) {
        listOf(btnGuardar, btnSeguir, btnDescartar, filaFotos, filaVisibilidad).forEach { it.isEnabled = activos }
    }

    private fun avisar(texto: String) =
        Snackbar.make(rootView, texto, Snackbar.LENGTH_LONG).setAnchorView(btnGuardar).show()
}

/** La ruta tal y como queda en el servidor, para abrir su detalle sin volver a pedirla. */
private fun NuevaRutaRequest.guardadaComo(id: Long, publicada: Boolean) = RutaResponse(
    id = id,
    nombre = nombre,
    descripcion = descripcion,
    fecha = fecha,
    horaInicio = horaInicio,
    horaFin = horaFin,
    distanciaKm = distanciaKm,
    duracionSegundos = duracionSegundos,
    duracionTotalSegundos = duracionTotalSegundos,
    velocidadMaxima = velocidadMaxima,
    inclinacionMaxima = inclinacionMaxima,
    inclinacionMaxIzquierda = inclinacionMaxIzquierda,
    inclinacionMaxDerecha = inclinacionMaxDerecha,
    origen = origen,
    motoId = motoId,
    dispositivoSerie = dispositivoSerie,
    publicada = publicada,
    claveSubida = claveSubida
)

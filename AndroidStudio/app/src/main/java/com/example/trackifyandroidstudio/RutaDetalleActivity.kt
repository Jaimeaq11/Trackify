package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import coil.load
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import kotlin.math.max

class RutaDetalleActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_RUTA = "extra_ruta"
        /** Un Maximo: abre también el mapa grande en el punto donde se hizo. */
        const val EXTRA_MAXIMO = "extra_maximo"
        /** Mensaje que el historial muestra en un Snackbar al volver (p. ej. "Ruta eliminada"). */
        const val EXTRA_MENSAJE = "extra_mensaje"
        private const val MAX_FOTOS = 5
        private const val CURVAS_A_LA_VISTA = 3
    }

    private lateinit var ruta: RutaResponse
    private lateinit var rootView: View
    private lateinit var btnMas: MaterialButton
    private lateinit var tvNombre: TextView
    private lateinit var tvFecha: TextView
    private lateinit var tvDescripcion: TextView
    private lateinit var mapa: MapaRuta
    private lateinit var esqueletoMapa: Esqueleto
    private lateinit var esqueletoCurvas: Esqueleto
    private lateinit var layoutMapaVacio: View
    private lateinit var tvMapaVacio: TextView
    private lateinit var btnReintentarMapa: MaterialButton
    private lateinit var scrollFotos: View
    private lateinit var contenedorFotos: LinearLayout
    private lateinit var tvFotosVacio: TextView
    private lateinit var btnAnadirFoto: MaterialButton

    /** Los puntos de la ruta; null mientras se cargan o si no se han podido cargar. */
    private var puntos: List<PuntoResponse>? = null

    /** Si los demás la ven en la comunidad; null si no se sabe todavía. */
    private var publicada: Boolean? = null

    private var fotos: List<FotoRutaResponse> = emptyList()
    private val token by lazy { "Bearer " + (SessionManager(this).obtenerToken() ?: "") }

    /** "Subiendo 2 de 4…" mientras se suben fotos; null si no se está subiendo nada. */
    private var textoSubida: String? = null

    private val visorFotos = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) { // se ha eliminado alguna
            setResult(Activity.RESULT_OK)
            cargarFotos()
        }
    }
    private val editarRuta = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        val editada = it.data?.let(::rutaDe)
        if (it.resultCode == Activity.RESULT_OK && editada != null) {
            ruta = editada
            mostrarDatosRuta()
            setResult(Activity.RESULT_OK)
            Snackbar.make(rootView, "Cambios guardados", Snackbar.LENGTH_SHORT).show()
        }
    }
    private val publicarRuta = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) {
            publicada = true
            Snackbar.make(rootView, "Ruta publicada", Snackbar.LENGTH_SHORT).show()
        }
    }
    private val añadirMoto = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) ponerMotoNueva()
    }
    private val elegirUnaFoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        alElegirFotos(listOfNotNull(uri))
    }
    private val elegirVariasFotos =
        registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_FOTOS)) { alElegirFotos(it) }

    private fun rutaDe(intent: Intent): RutaResponse? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_RUTA, RutaResponse::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra(EXTRA_RUTA) as? RutaResponse
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge() // el mapa llega hasta arriba, por detrás de la barra de estado
        super.onCreate(savedInstanceState)
        MapaRutaHelper.inicializar(this) // antes de inflar el MapView
        setContentView(R.layout.activity_ruta_detalle)
        val rutaRecibida = rutaDe(intent)
        if (rutaRecibida == null) {
            finish()
            return
        }
        ruta = rutaRecibida

        rootView = findViewById(R.id.rootRutaDetalle)
        prepararBarraFlotante(rootView, findViewById(R.id.scrollDetalle), findViewById(R.id.zonaMapa)) { finish() }
        btnMas = findViewById(R.id.btnMas)
        btnMas.setOnClickListener { abrirMenu() }

        tvNombre = findViewById(R.id.tvDetalleNombre)
        tvFecha = findViewById(R.id.tvDetalleFecha)
        tvDescripcion = findViewById(R.id.tvDetalleDescripcion)

        esqueletoMapa = findViewById(R.id.esqueletoMapa)
        esqueletoCurvas = findViewById(R.id.esqueletoCurvas)
        layoutMapaVacio = findViewById(R.id.layoutMapaVacio)
        tvMapaVacio = findViewById(R.id.tvMapaVacio)
        btnReintentarMapa = findViewById(R.id.btnReintentarMapa)
        mapa = MapaRuta(findViewById(R.id.mapaRuta), this, interactivo = false)
        findViewById<View>(R.id.capaToqueMapa).setOnClickListener { abrirMapa() }
        btnReintentarMapa.setOnClickListener { cargarTrazada() }

        scrollFotos = findViewById(R.id.scrollFotos)
        contenedorFotos = findViewById(R.id.contenedorFotos)
        tvFotosVacio = findViewById(R.id.tvFotosVacio)
        btnAnadirFoto = findViewById(R.id.btnAnadirFoto)
        btnAnadirFoto.setOnClickListener { elegirFotos() }

        findViewById<View>(R.id.btnAvisoMotoAnadir).setOnClickListener {
            añadirMoto.launch(Intent(this, MotoFormActivity::class.java))
        }
        findViewById<View>(R.id.btnAvisoMotoCerrar).setOnClickListener {
            Ajustes.cerrarAvisoMoto(this, SessionManager(this).obtenerEmail())
            AvisoMoto.quitar(this)
            pintarAvisoMoto()
        }

        mostrarDatosRuta()
        cargarTrazada()
        ponerEsqueletoFotos()
        cargarFotos()
        mirarSiEstaPublicada()
        // Desde un récord: el mapa en ese punto, y al volver atrás está la ruta
        if (savedInstanceState == null) {
            intent.getStringExtra(EXTRA_MAXIMO)?.let {
                startActivity(MapaRutaActivity.intent(this, ruta.id, ruta.nombre, maximo = Maximo.valueOf(it)))
            }
        }
    }

    // ---------- Aviso de moto ----------

    private fun pintarAvisoMoto() {
        val sesion = SessionManager(this)
        findViewById<View>(R.id.avisoMoto).isVisible =
            AvisoMoto.saleEnRuta(ruta.motoId, sesion.obtenerMotos(), Ajustes.avisoMotoCerrado(this, sesion.obtenerEmail()))
    }

    /** La moto recién añadida se le pone a esta ruta, que es por la que se ha preguntado. */
    private fun ponerMotoNueva() {
        val fallo = "Moto añadida, pero no se pudo poner en esta ruta"
        RetrofitClient.api.obtenerMotos(token).enqueue(object : Callback<List<MotoResponse>> {
            override fun onResponse(call: Call<List<MotoResponse>>, response: Response<List<MotoResponse>>) {
                val motos = response.body()
                if (motos != null) SessionManager(this@RutaDetalleActivity).guardarMotos(motos)
                if (isFinishing || isDestroyed) return
                pintarAvisoMoto()
                val moto = motos?.maxByOrNull { it.id }
                if (moto == null) {
                    Snackbar.make(rootView, fallo, Snackbar.LENGTH_LONG).show()
                    return
                }
                val cambios = ActualizarRutaRequest(ruta.nombre, ruta.descripcion.orEmpty(), moto.id)
                RetrofitClient.api.actualizarRuta(token, ruta.id, cambios).enqueue(object : Callback<RutaResponse> {
                    override fun onResponse(call: Call<RutaResponse>, response: Response<RutaResponse>) {
                        if (isFinishing || isDestroyed) return
                        val editada = response.body()
                        if (editada != null) {
                            ruta = editada
                            mostrarDatosRuta()
                            setResult(Activity.RESULT_OK)
                        }
                        Snackbar.make(rootView, if (editada != null) "Moto añadida a la ruta" else fallo, Snackbar.LENGTH_LONG).show()
                    }

                    override fun onFailure(call: Call<RutaResponse>, t: Throwable) {
                        if (!isFinishing && !isDestroyed) Snackbar.make(rootView, fallo, Snackbar.LENGTH_LONG).show()
                    }
                })
            }

            override fun onFailure(call: Call<List<MotoResponse>>, t: Throwable) {
                if (!isFinishing && !isDestroyed) Snackbar.make(rootView, fallo, Snackbar.LENGTH_LONG).show()
            }
        })
    }

    /** Pide los puntos GPS de la ruta y pinta con ellos la trazada y las curvas. */
    private fun cargarTrazada() {
        val token = SessionManager(this).obtenerToken() ?: ""
        esqueletoMapa.mostrar()
        // Solo si va a salir la tarjeta: las rutas sin inclinación medida no la tienen
        if (max(ruta.inclinacionMaxIzquierda, ruta.inclinacionMaxDerecha) > 0) esqueletoCurvas.mostrar()
        layoutMapaVacio.visibility = View.GONE
        findViewById<View>(R.id.tvAtribucionDetalle).isVisible = true

        PuntosRuta.pedir("Bearer $token", ruta.id) { puntos ->
            if (isFinishing || isDestroyed) return@pedir
            esqueletoMapa.ocultar()
            esqueletoCurvas.ocultar()
            if (puntos == null) {
                mostrarMapaVacio("No se pudo cargar el mapa. Revisa tu conexión.", reintentar = true)
                return@pedir
            }
            this.puntos = puntos
            if (MapaRutaHelper.puntosValidos(puntos).isEmpty()) {
                mostrarMapaVacio("Esta ruta no tiene datos GPS", reintentar = false)
                return@pedir
            }
            // Todos los puntos: los que no tienen GPS marcan los cortes. El margen deja libres los botones de arriba
            mapa.pintarTrazada(puntos, margenDp = 60)
            pintarCurvas(recorridoDe(puntos))
        }
    }

    // ---------- Curvas ----------

    private fun pintarCurvas(recorrido: List<PuntoKm>) {
        // Las rutas antiguas no guardan el lado: sin él no se sabe dónde acaba una curva y empieza la siguiente
        findViewById<View>(R.id.seccionCurvas).isVisible = recorrido.any { it.punto.lado != null }
        val curvas = curvasDe(recorrido)
        findViewById<TextView>(R.id.tvCuantasCurvas).text = when {
            curvas.isEmpty() -> "En ninguna te has inclinado 15° o más."
            curvas.size <= CURVAS_A_LA_VISTA -> "${curvas.size} en total."
            else -> "${curvas.size} en total. Estas son las tres más inclinadas:"
        }
        fun ir(curva: Curva) = abrirMapa(recorrido.indexOf(curva.maximo))
        findViewById<LinearLayout>(R.id.contenedorCurvas).apply {
            removeAllViews()
            curvas.sortedByDescending { it.grados }.take(CURVAS_A_LA_VISTA).forEach { curva ->
                addView(layoutInflater.inflate(R.layout.item_curva, this, false).apply { pintarCurva(curva) { ir(curva) } })
            }
        }
        findViewById<MaterialButton>(R.id.btnVerCurvas).apply {
            isVisible = curvas.size > CURVAS_A_LA_VISTA
            setOnClickListener { HojaCurvas(this@RutaDetalleActivity, curvas, ::ir).abrir() }
        }
    }

    /** El mapa en grande, con ese punto de recorridoDe() ya elegido si se viene de una curva. */
    private fun abrirMapa(punto: Int? = null) =
        startActivity(MapaRutaActivity.intent(this, ruta.id, ruta.nombre, punto))

    private fun mostrarMapaVacio(mensaje: String, reintentar: Boolean) {
        tvMapaVacio.text = mensaje
        btnReintentarMapa.visibility = if (reintentar) View.VISIBLE else View.GONE
        layoutMapaVacio.visibility = View.VISIBLE
        findViewById<View>(R.id.tvAtribucionDetalle).isVisible = false // no se ve ningún mapa
    }

    private fun mostrarDatosRuta() {
        tvNombre.text = ruta.nombre
        tituloBarraFlotante(ruta.nombre)
        val inicio = ruta.horaInicio?.takeIf { it.isNotBlank() }?.let { Formato.hora(it) }
        val fin = ruta.horaFin?.takeIf { it.isNotBlank() }?.let { Formato.hora(it) }
        tvFecha.text = listOfNotNull(
            Formato.fecha(ruta.fecha) + when {
                inicio != null && fin != null -> ", $inicio – $fin"
                inicio != null -> ", $inicio"
                else -> ""
            },
            ruta.motoNombre?.takeIf { it.isNotBlank() }
        ).joinToString("\n")

        pintarAvisoMoto()
        tvDescripcion.text = ruta.descripcion
        findViewById<View>(R.id.seccionDescripcion).isVisible = !ruta.descripcion.isNullOrBlank()

        val kmhMedia = if (ruta.duracionSegundos > 0) ruta.distanciaKm / (ruta.duracionSegundos / 3600.0) else 0.0
        findViewById<View>(R.id.tarjetaRecorrido).pintarRecorrido(
            ruta.distanciaKm,
            listOf(
                filaTiempo(ruta.duracionSegundos, ruta.duracionTotalSegundos),
                FilaRecorrido(
                    "Velocidad", "Media" to Formato.velocidad(kmhMedia), "Máxima" to Formato.velocidad(ruta.velocidadMaxima)
                )
            )
        )
        findViewById<View>(R.id.tarjetaInclinacion).pintarInclinacion(ruta.inclinacionMaxIzquierda, ruta.inclinacionMaxDerecha)
    }

    private fun abrirMenu() {
        PopupMenu(this, btnMas, Gravity.END).apply {
            inflate(R.menu.menu_ruta_detalle)
            menu.findItem(R.id.accion_publicar_ruta).isVisible = publicada != true
            menu.findItem(R.id.accion_dejar_de_publicar).isVisible = publicada == true
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.accion_publicar_ruta -> publicarRuta.launch(PublicarRutaActivity.intent(this@RutaDetalleActivity, ruta.id))
                    R.id.accion_dejar_de_publicar -> confirmarDejarDePublicar()
                    R.id.accion_compartir_imagen -> conRecorrido(::abrirCompartirImagen)
                    R.id.accion_exportar_gpx -> conRecorrido(::exportarGpx)
                    R.id.accion_editar_ruta -> editarRuta.launch(EditarRutaActivity.intent(this@RutaDetalleActivity, ruta))
                    R.id.accion_eliminar_ruta -> mostrarDialogoBorrar()
                }
                true
            }
            show()
        }
    }

    // ---------- Comunidad ----------

    /** Si falla no se avisa: el menú ofrece publicarla, que con una ya publicada no la duplica. */
    private fun mirarSiEstaPublicada() {
        if (!SessionManager(this).enComunidad()) return
        RetrofitClient.comunidad.estaPublicada(ruta.id).responder(this, alFallar = {}) { publicada = it?.publicada }
    }

    private fun confirmarDejarDePublicar() {
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Dejar de publicar esta ruta?")
            .setMessage("Los demás dejarán de verla y perderá sus «me gusta». Tú la sigues teniendo aquí.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Dejar de publicar") { _, _ -> dejarDePublicar() }
            .show()
            .marcarDestructivo()
    }

    private fun dejarDePublicar() {
        RetrofitClient.comunidad.dejarDePublicar(ruta.id).responder(this, alFallar = { errorDeRed(it, ::dejarDePublicar) }) {
            publicada = false
            Comunidad.feedViejo = true
            Snackbar.make(rootView, "Los demás ya no ven esta ruta", Snackbar.LENGTH_SHORT).show()
        }
    }

    // ---------- Compartir ----------

    /** Sin recorrido no hay nada que compartir: se dice por qué. */
    private fun conRecorrido(accion: (List<PuntoResponse>) -> Unit) {
        val puntos = puntos
        when {
            puntos == null && esqueletoMapa.isVisible ->
                Snackbar.make(rootView, "El recorrido se está cargando. Prueba en unos segundos.", Snackbar.LENGTH_LONG).show()
            puntos == null -> errorDeRed("No se pudo cargar el recorrido") { cargarTrazada() }
            MapaRutaHelper.puntosValidos(puntos).isEmpty() ->
                Snackbar.make(rootView, "Esta ruta no tiene datos GPS", Snackbar.LENGTH_LONG).show()
            else -> accion(puntos)
        }
    }

    private fun abrirCompartirImagen(puntos: List<PuntoResponse>) {
        HojaCompartir(this, ruta, puntos, ::falloAlCompartir) {
            Snackbar.make(rootView, "Imagen guardada en la galería", Snackbar.LENGTH_LONG).show()
        }.abrir()
    }

    /** El aviso sale hasta que exporta una vez; si cancela, volverá a salir. */
    private fun exportarGpx(puntos: List<PuntoResponse>) {
        if (Ajustes.avisoGpxVisto(this)) {
            CompartirRuta.gpx(this, ruta, puntos, ::falloAlCompartir)
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("El GPX lleva el recorrido exacto")
            .setMessage(
                "Quien lo reciba verá dónde empieza y dónde acaba la ruta. Si has salido desde casa, sabrá dónde vives."
            )
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Exportar GPX") { _, _ ->
                Ajustes.guardarAvisoGpxVisto(this)
                CompartirRuta.gpx(this, ruta, puntos, ::falloAlCompartir)
            }
            .show()
    }

    private fun falloAlCompartir() {
        Snackbar.make(rootView, "No se pudo crear el archivo. Revisa el espacio libre del móvil.", Snackbar.LENGTH_LONG).show()
    }

    private fun mostrarDialogoBorrar() {
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Eliminar esta ruta?")
            .setMessage("Se borrará «${ruta.nombre}» con todos sus datos. Esta acción no se puede deshacer.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Eliminar ruta") { _, _ ->
                borrarRutaEnServidor()
            }
            .show()
            .marcarDestructivo()
    }

    private fun borrarRutaEnServidor() {
        val token = SessionManager(this).obtenerToken() ?: ""
        setCargando(true)

        RetrofitClient.api.eliminarRuta("Bearer $token", ruta.id).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                setCargando(false)
                if (response.isSuccessful) {
                    setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_MENSAJE, "Ruta eliminada"))
                    finish()
                } else {
                    errorDeRed("No se pudo eliminar la ruta") { borrarRutaEnServidor() }
                }
            }

            override fun onFailure(call: Call<Void>, t: Throwable) {
                setCargando(false)
                errorDeRed("No se pudo eliminar la ruta. Revisa tu conexión.") { borrarRutaEnServidor() }
            }
        })
    }

    // ---------- Fotos de la ruta ----------

    /** El listado ya dice cuántas fotos hay: se guarda el sitio de cada una hasta que lleguen. */
    private fun ponerEsqueletoFotos() {
        val lado = ladoFoto()
        val hueco = (8 * resources.displayMetrics.density).toInt()
        repeat(ruta.fotos.orEmpty().size) {
            val esqueleto = Esqueleto(this)
            esqueleto.addView(layoutInflater.inflate(R.layout.esqueleto_foto, esqueleto, false))
            contenedorFotos.addView(esqueleto, LinearLayout.LayoutParams(lado, lado).apply { marginEnd = hueco })
            esqueleto.mostrar()
        }
        scrollFotos.isVisible = contenedorFotos.childCount > 0
    }

    /** Caben tres en la tarjeta: el ancho de la pantalla menos sus márgenes y los dos huecos. */
    private fun ladoFoto() = ((resources.configuration.screenWidthDp - 80) / 3 * resources.displayMetrics.density).toInt()

    private fun quitarEsqueletoFotos() {
        if (contenedorFotos.getChildAt(0) !is Esqueleto) return
        contenedorFotos.removeAllViews()
        scrollFotos.isVisible = false
    }

    private fun cargarFotos() {
        RetrofitClient.api.obtenerFotosRuta(token, ruta.id).enqueue(object : Callback<List<FotoRutaResponse>> {
            override fun onResponse(call: Call<List<FotoRutaResponse>>, response: Response<List<FotoRutaResponse>>) {
                if (isFinishing || isDestroyed) return
                val lista = response.body()
                if (response.isSuccessful && lista != null) {
                    fotos = lista
                    pintarFotos()
                } else {
                    quitarEsqueletoFotos()
                    tvFotosVacio.text = "No se pudieron cargar las fotos"
                }
            }

            override fun onFailure(call: Call<List<FotoRutaResponse>>, t: Throwable) {
                if (isFinishing || isDestroyed) return
                quitarEsqueletoFotos()
                tvFotosVacio.text = "No se pudieron cargar las fotos. Revisa tu conexión."
            }
        })
    }

    private fun pintarFotos() {
        val densidad = resources.displayMetrics.density
        val lado = ladoFoto()
        contenedorFotos.removeAllViews()
        fotos.forEachIndexed { i, foto ->
            val tarjeta = MaterialCardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(lado, lado).apply { marginEnd = (8 * densidad).toInt() }
                radius = 14 * densidad
                cardElevation = 0f
                strokeWidth = 0
                isClickable = true
                isFocusable = true
                contentDescription = "Ver foto ${i + 1} de ${fotos.size}"
                setOnClickListener {
                    visorFotos.launch(VisorFotosActivity.intent(this@RutaDetalleActivity, ruta.id, fotos, i))
                }
            }
            val imagen = ImageView(this).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                scaleType = ImageView.ScaleType.CENTER_CROP
                load(foto.miniatura ?: foto.url) { crossfade(true) }
            }
            tarjeta.addView(imagen)
            contenedorFotos.addView(tarjeta)
        }
        scrollFotos.visibility = if (fotos.isEmpty()) View.GONE else View.VISIBLE
        tvFotosVacio.visibility = if (fotos.isEmpty()) View.VISIBLE else View.GONE
        tvFotosVacio.text = "Añade hasta $MAX_FOTOS fotos para recordar la ruta."
        // El botón se queda visible pero deshabilitado con el motivo
        btnAnadirFoto.isEnabled = fotos.size < MAX_FOTOS && textoSubida == null
        btnAnadirFoto.text = textoSubida ?: if (fotos.size < MAX_FOTOS) "Añadir fotos" else "Máximo de $MAX_FOTOS fotos"
    }

    /** Abre la galería para elegir todas las que quepan (hasta completar MAX_FOTOS). */
    private fun elegirFotos() {
        val huecos = MAX_FOTOS - fotos.size
        val soloImagenes = ActivityResultContracts.PickVisualMedia.ImageOnly
        // El selector múltiple de Android exige un máximo de 2 o más
        if (huecos > 1) elegirVariasFotos.launch(PickVisualMediaRequest(soloImagenes, maxItems = huecos))
        else if (huecos == 1) elegirUnaFoto.launch(PickVisualMediaRequest(soloImagenes))
    }

    /** En algunos móviles la galería deja elegir más de las que caben: las que sobran no se suben. */
    private fun alElegirFotos(uris: List<Uri>) {
        if (textoSubida != null) return // "Reintentar" pulsado con otra tanda subiéndose
        val caben = uris.take(MAX_FOTOS - fotos.size)
        if (caben.isEmpty()) return
        subirFotos(caben, sobran = uris.size - caben.size)
    }

    /** Sube las fotos de una en una; si alguna falla sigue con las demás y al final ofrece reintentarla. */
    private fun subirFotos(
        uris: List<Uri>,
        posicion: Int = 0,
        fallidas: List<Uri> = emptyList(),
        error: String? = null,
        sobran: Int = 0
    ) {
        if (posicion == uris.size) {
            textoSubida = null
            pintarFotos()
            avisarSubida(uris.size - fallidas.size, fallidas, error, sobran)
            return
        }
        textoSubida = if (uris.size == 1) "Subiendo foto…" else "Subiendo ${posicion + 1} de ${uris.size}…"
        pintarFotos()
        subirFoto(uris[posicion]) { mensajeError ->
            if (mensajeError == null) subirFotos(uris, posicion + 1, fallidas, error, sobran)
            else subirFotos(uris, posicion + 1, fallidas + uris[posicion], mensajeError, sobran)
        }
    }

    private fun avisarSubida(subidas: Int, fallidas: List<Uri>, error: String?, sobran: Int) {
        when {
            fallidas.size == 1 && subidas == 0 -> errorDeRed(error.orEmpty()) { alElegirFotos(fallidas) }
            fallidas.isNotEmpty() -> errorDeRed(
                if (fallidas.size == 1) "No se pudo subir 1 foto" else "No se pudieron subir ${fallidas.size} fotos"
            ) { alElegirFotos(fallidas) }
            sobran > 0 -> Snackbar.make(
                rootView, "Solo caben $MAX_FOTOS fotos por ruta: se han añadido las primeras", Snackbar.LENGTH_LONG
            ).show()
            else -> Snackbar.make(
                rootView, if (subidas == 1) "Foto añadida" else "$subidas fotos añadidas", Snackbar.LENGTH_SHORT
            ).show()
        }
    }

    /** [alTerminar] recibe null si se subió, o el motivo si falló. */
    private fun subirFoto(uri: Uri, alTerminar: (String?) -> Unit) {
        SubidaFotos.preparar(this, uri) { parte ->
            if (isFinishing || isDestroyed) return@preparar
            if (parte == null) {
                alTerminar("No se pudo leer esa imagen")
                return@preparar
            }
            RetrofitClient.api.subirFotoRuta(token, ruta.id, parte).enqueue(object : Callback<FotoRutaResponse> {
                override fun onResponse(call: Call<FotoRutaResponse>, response: Response<FotoRutaResponse>) {
                    if (isFinishing || isDestroyed) return
                    val nueva = response.body()
                    if (response.isSuccessful && nueva != null) {
                        fotos = fotos + nueva
                        setResult(Activity.RESULT_OK) // el listado enseña las miniaturas
                        alTerminar(null)
                    } else {
                        alTerminar(response.mensajeError() ?: "No se pudo subir la foto")
                    }
                }

                override fun onFailure(call: Call<FotoRutaResponse>, t: Throwable) {
                    if (isFinishing || isDestroyed) return
                    alTerminar("No se pudo subir la foto. Revisa tu conexión.")
                }
            })
        }
    }

    private fun errorDeRed(mensaje: String, reintentar: () -> Unit) {
        Snackbar.make(rootView, mensaje, Snackbar.LENGTH_LONG)
            .setAction("Reintentar") { reintentar() }
            .show()
    }

    private fun setCargando(cargando: Boolean) {
        btnMas.isEnabled = !cargando
        if (cargando) Snackbar.make(rootView, "Eliminando la ruta…", Snackbar.LENGTH_INDEFINITE).show()
    }
}

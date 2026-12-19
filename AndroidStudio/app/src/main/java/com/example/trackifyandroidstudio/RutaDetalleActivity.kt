package com.example.trackifyandroidstudio

import android.app.Activity
import android.content.DialogInterface
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import coil.load
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import org.osmdroid.views.MapView
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class RutaDetalleActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_RUTA = "extra_ruta"
        /** Mensaje que el historial muestra en un Snackbar al volver (p. ej. "Ruta eliminada"). */
        const val EXTRA_MENSAJE = "extra_mensaje"
        private const val MAX_FOTOS = 5
    }

    private lateinit var ruta: RutaResponse
    private lateinit var rootView: View
    private lateinit var topAppBar: MaterialToolbar
    private lateinit var progressDetalle: LinearProgressIndicator
    private lateinit var tvNombre: TextView
    private lateinit var tvFecha: TextView
    private lateinit var tvHorario: TextView
    private lateinit var tvDescripcion: TextView
    private lateinit var tvInclinacion: TextView
    private lateinit var tvLados: TextView
    private lateinit var tvVelocidad: TextView
    private lateinit var tvDistancia: TextView
    private lateinit var tvDuracion: TextView
    private lateinit var tvDuracionTotal: TextView
    private lateinit var mapa: MapView
    private lateinit var progressMapa: CircularProgressIndicator
    private lateinit var layoutMapaVacio: View
    private lateinit var tvMapaVacio: TextView
    private lateinit var btnReintentarMapa: MaterialButton
    private lateinit var btnAmpliarMapa: MaterialButton
    private lateinit var tvMoto: TextView
    private lateinit var tvTituloFotos: TextView
    private lateinit var progressFotos: CircularProgressIndicator
    private lateinit var scrollFotos: View
    private lateinit var contenedorFotos: LinearLayout
    private lateinit var tvFotosVacio: TextView
    private lateinit var btnAnadirFoto: MaterialButton

    private var fotos: List<FotoRutaResponse> = emptyList()
    private var motos: List<MotoResponse> = emptyList()
    private val token by lazy { "Bearer " + (SessionManager(this).obtenerToken() ?: "") }

    /** "Subiendo 2 de 4…" mientras se suben fotos; null si no se está subiendo nada. */
    private var textoSubida: String? = null

    private val elegirUnaFoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        alElegirFotos(listOfNotNull(uri))
    }
    private val elegirVariasFotos =
        registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_FOTOS)) { alElegirFotos(it) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapaRutaHelper.inicializar(this) // antes de inflar el MapView
        setContentView(R.layout.activity_ruta_detalle)
        Animaciones.entradaContenido(this)

        val rutaRecibida = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(EXTRA_RUTA, RutaResponse::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getSerializableExtra(EXTRA_RUTA) as? RutaResponse
        }

        if (rutaRecibida == null) {
            finish()
            return
        }
        ruta = rutaRecibida

        rootView = findViewById(R.id.rootRutaDetalle)
        val appBar = findViewById<AppBarLayout>(R.id.appBarDetalle)
        val scrollDetalle = findViewById<View>(R.id.scrollDetalle)
        ViewCompat.setOnApplyWindowInsetsListener(appBar) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = systemBars.top)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(scrollDetalle) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(bottom = systemBars.bottom)
            insets
        }

        topAppBar = findViewById(R.id.topAppBarDetalle)
        topAppBar.setNavigationOnClickListener { finish() }
        // Acciones secundarias en el menú ⋮ de la toolbar
        topAppBar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.accion_editar_ruta -> { mostrarDialogoEditar(); true }
                R.id.accion_eliminar_ruta -> { mostrarDialogoBorrar(); true }
                else -> false
            }
        }

        progressDetalle = findViewById(R.id.progressDetalle)
        tvNombre = findViewById(R.id.tvDetalleNombre)
        tvFecha = findViewById(R.id.tvDetalleFecha)
        tvHorario = findViewById(R.id.tvDetalleHorario)
        tvDescripcion = findViewById(R.id.tvDetalleDescripcion)
        tvInclinacion = findViewById(R.id.tvDetalleInclinacion)
        tvLados = findViewById(R.id.tvDetalleLados)
        tvVelocidad = findViewById(R.id.tvDetalleVelocidad)
        tvDistancia = findViewById(R.id.tvDetalleDistancia)
        tvDuracion = findViewById(R.id.tvDetalleDuracion)
        tvDuracionTotal = findViewById(R.id.tvDetalleDuracionTotal)

        mapa = findViewById(R.id.mapaRuta)
        progressMapa = findViewById(R.id.progressMapa)
        layoutMapaVacio = findViewById(R.id.layoutMapaVacio)
        tvMapaVacio = findViewById(R.id.tvMapaVacio)
        btnReintentarMapa = findViewById(R.id.btnReintentarMapa)
        btnAmpliarMapa = findViewById(R.id.btnAmpliarMapa)
        MapaRutaHelper.prepararMapa(mapa, interactivo = false)
        // Tocar la vista previa o "Ampliar" → mapa a pantalla completa
        val abrirMapa = View.OnClickListener {
            startActivity(MapaRutaActivity.intent(this, ruta.id, ruta.nombre))
        }
        findViewById<View>(R.id.capaToqueMapa).setOnClickListener(abrirMapa)
        btnAmpliarMapa.setOnClickListener(abrirMapa)
        btnReintentarMapa.setOnClickListener { cargarTrazada() }

        tvMoto = findViewById(R.id.tvDetalleMoto)
        tvTituloFotos = findViewById(R.id.tvTituloFotos)
        progressFotos = findViewById(R.id.progressFotos)
        scrollFotos = findViewById(R.id.scrollFotos)
        contenedorFotos = findViewById(R.id.contenedorFotos)
        tvFotosVacio = findViewById(R.id.tvFotosVacio)
        btnAnadirFoto = findViewById(R.id.btnAnadirFoto)
        btnAnadirFoto.setOnClickListener { elegirFotos() }

        mostrarDatosRuta()
        cargarTrazada()
        cargarFotos()
        cargarMotos()
    }

    override fun onResume() {
        super.onResume()
        if (::mapa.isInitialized) mapa.onResume()
    }

    override fun onPause() {
        super.onPause()
        if (::mapa.isInitialized) mapa.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::mapa.isInitialized) mapa.onDetach()
    }

    /** Pide los puntos GPS de la ruta y pinta la trazada en el mapa. */
    private fun cargarTrazada() {
        val token = SessionManager(this).obtenerToken() ?: ""
        progressMapa.visibility = View.VISIBLE
        layoutMapaVacio.visibility = View.GONE

        RetrofitClient.api.obtenerPuntosRuta("Bearer $token", ruta.id)
            .enqueue(object : Callback<List<PuntoResponse>> {
                override fun onResponse(call: Call<List<PuntoResponse>>, response: Response<List<PuntoResponse>>) {
                    if (isFinishing || isDestroyed) return
                    progressMapa.visibility = View.GONE
                    val puntos = response.body()
                    if (!response.isSuccessful || puntos == null) {
                        mostrarMapaVacio("No se pudo cargar el mapa", reintentar = true)
                        return
                    }
                    val validos = MapaRutaHelper.puntosValidos(puntos)
                    if (validos.isEmpty()) {
                        mostrarMapaVacio("Esta ruta no tiene datos GPS", reintentar = false)
                        return
                    }
                    btnAmpliarMapa.visibility = View.VISIBLE
                    MapaRutaHelper.pintarTrazada(mapa, validos)
                }

                override fun onFailure(call: Call<List<PuntoResponse>>, t: Throwable) {
                    if (isFinishing || isDestroyed) return
                    progressMapa.visibility = View.GONE
                    mostrarMapaVacio("No se pudo cargar el mapa. Revisa tu conexión.", reintentar = true)
                }
            })
    }

    private fun mostrarMapaVacio(mensaje: String, reintentar: Boolean) {
        tvMapaVacio.text = mensaje
        btnReintentarMapa.visibility = if (reintentar) View.VISIBLE else View.GONE
        layoutMapaVacio.visibility = View.VISIBLE
        btnAmpliarMapa.visibility = View.GONE
    }

    private fun mostrarDatosRuta() {
        tvNombre.text = ruta.nombre
        tvFecha.text = Formato.fecha(ruta.fecha)

        val inicio = ruta.horaInicio?.takeIf { it.isNotBlank() }?.let { Formato.hora(it) }
        val fin = ruta.horaFin?.takeIf { it.isNotBlank() }?.let { Formato.hora(it) }
        tvHorario.text = when {
            inicio != null && fin != null -> "$inicio – $fin"
            inicio != null -> "Inicio: $inicio"
            else -> ""
        }
        tvHorario.visibility = if (tvHorario.text.isEmpty()) View.GONE else View.VISIBLE

        if (ruta.descripcion.isNullOrBlank()) {
            tvDescripcion.text = "Sin descripción"
            tvDescripcion.setTextColor(ContextCompat.getColor(this, R.color.md_theme_onSurfaceVariant))
        } else {
            tvDescripcion.text = ruta.descripcion
            tvDescripcion.setTextColor(ContextCompat.getColor(this, R.color.md_theme_onSurface))
        }

        if (ruta.motoNombre.isNullOrBlank()) {
            tvMoto.visibility = View.GONE
        } else {
            tvMoto.text = ruta.motoNombre
            tvMoto.visibility = View.VISIBLE
        }

        tvInclinacion.text = Formato.inclinacion(ruta.inclinacionMaxima)
        tvLados.text = Formato.lados(ruta.inclinacionMaxIzquierda, ruta.inclinacionMaxDerecha)
        tvVelocidad.text = Formato.velocidad(ruta.velocidadMaxima)
        tvDistancia.text = Formato.distancia(ruta.distanciaKm)
        tvDuracion.text = Formato.duracion(ruta.duracionSegundos)
        // Con paradas: arriba el tiempo en marcha y debajo el total
        val total = Formato.totalConParadas(ruta.duracionSegundos, ruta.duracionTotalSegundos)
        tvDuracionTotal.text = total
        tvDuracionTotal.visibility = if (total == null) View.GONE else View.VISIBLE
    }

    private fun mostrarDialogoEditar() {
        val paddingPx = (20 * resources.displayMetrics.density).toInt()
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(paddingPx, paddingPx / 2, paddingPx, 0)
        }

        val tilNombre = TextInputLayout(
            this,
            null,
            com.google.android.material.R.attr.textInputOutlinedStyle
        ).apply {
            hint = "Nombre de la ruta"
        }
        val etNombre = TextInputEditText(tilNombre.context).apply {
            setText(ruta.nombre)
        }
        tilNombre.addView(etNombre)

        val tilDescripcion = TextInputLayout(
            this,
            null,
            com.google.android.material.R.attr.textInputOutlinedStyle
        ).apply {
            hint = "Descripción (opcional)"
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = (12 * resources.displayMetrics.density).toInt()
            }
        }
        val etDescripcion = TextInputEditText(tilDescripcion.context).apply {
            setText(ruta.descripcion ?: "")
            minLines = 2
        }
        tilDescripcion.addView(etDescripcion)

        container.addView(tilNombre)
        container.addView(tilDescripcion)

        // Moto de la ruta (solo si el usuario tiene alguna)
        val opcionesMoto = listOf("Sin moto") + motos.map { it.nombre }
        var motoElegida = motos.indexOfFirst { it.id == ruta.motoId } + 1 // 0 = sin moto
        if (motos.isNotEmpty()) {
            val tilMoto = TextInputLayout(
                this,
                null,
                com.google.android.material.R.attr.textInputOutlinedExposedDropdownMenuStyle
            ).apply {
                hint = "Moto"
                endIconMode = TextInputLayout.END_ICON_DROPDOWN_MENU
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = (12 * resources.displayMetrics.density).toInt()
                }
            }
            val actvMoto = MaterialAutoCompleteTextView(tilMoto.context).apply {
                inputType = android.text.InputType.TYPE_NULL
                setAdapter(ArrayAdapter(this@RutaDetalleActivity, android.R.layout.simple_list_item_1, opcionesMoto))
                setText(opcionesMoto[motoElegida], false)
                setOnItemClickListener { _, _, posicion, _ -> motoElegida = posicion }
            }
            tilMoto.addView(actvMoto)
            container.addView(tilMoto)
        }

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Editar ruta")
            .setView(container)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Guardar", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val nuevoNombre = etNombre.text?.toString()?.trim().orEmpty()
                val nuevaDesc = etDescripcion.text?.toString()?.trim().orEmpty()
                if (nuevoNombre.isEmpty()) {
                    tilNombre.error = "Ponle un nombre a la ruta"
                    return@setOnClickListener
                }
                tilNombre.error = null
                dialog.dismiss()
                // 0 = quitar la moto; null = dejarla como está (si no hay motos no se toca)
                val motoId = when {
                    motos.isEmpty() -> null
                    motoElegida == 0 -> 0L
                    else -> motos[motoElegida - 1].id
                }
                actualizarRutaEnServidor(nuevoNombre, nuevaDesc, motoId)
            }
        }
        dialog.show()
    }

    private fun actualizarRutaEnServidor(nuevoNombre: String, nuevaDescripcion: String, motoId: Long?) {
        val token = SessionManager(this).obtenerToken() ?: ""
        setCargando(true)

        RetrofitClient.api.actualizarRuta(
            "Bearer $token",
            ruta.id,
            ActualizarRutaRequest(nuevoNombre, nuevaDescripcion, motoId)
        ).enqueue(object : Callback<RutaResponse> {
            override fun onResponse(call: Call<RutaResponse>, response: Response<RutaResponse>) {
                setCargando(false)
                val rutaActualizada = response.body()
                if (response.isSuccessful && rutaActualizada != null) {
                    ruta = rutaActualizada
                    mostrarDatosRuta()
                    setResult(Activity.RESULT_OK)
                    Snackbar.make(rootView, "Ruta actualizada", Snackbar.LENGTH_SHORT).show()
                } else {
                    errorDeRed("No se pudieron guardar los cambios") {
                        actualizarRutaEnServidor(nuevoNombre, nuevaDescripcion, motoId)
                    }
                }
            }

            override fun onFailure(call: Call<RutaResponse>, t: Throwable) {
                setCargando(false)
                errorDeRed("No se pudieron guardar los cambios. Revisa tu conexión.") {
                    actualizarRutaEnServidor(nuevoNombre, nuevaDescripcion, motoId)
                }
            }
        })
    }

    private fun mostrarDialogoBorrar() {
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Eliminar esta ruta?")
            .setMessage("Se borrará «${ruta.nombre}» con todos sus datos. Esta acción no se puede deshacer.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Eliminar") { _, _ ->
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

    // ---------- Motos (para el selector de editar) ----------

    private fun cargarMotos() {
        RetrofitClient.api.obtenerMotos(token).enqueue(object : Callback<List<MotoResponse>> {
            override fun onResponse(call: Call<List<MotoResponse>>, response: Response<List<MotoResponse>>) {
                motos = response.body().orEmpty()
            }

            override fun onFailure(call: Call<List<MotoResponse>>, t: Throwable) {
                // Sin motos el diálogo de editar simplemente no muestra el selector
            }
        })
    }

    // ---------- Fotos de la ruta ----------

    private fun cargarFotos() {
        progressFotos.visibility = View.VISIBLE
        RetrofitClient.api.obtenerFotosRuta(token, ruta.id).enqueue(object : Callback<List<FotoRutaResponse>> {
            override fun onResponse(call: Call<List<FotoRutaResponse>>, response: Response<List<FotoRutaResponse>>) {
                if (isFinishing || isDestroyed) return
                progressFotos.visibility = View.GONE
                val lista = response.body()
                if (response.isSuccessful && lista != null) {
                    fotos = lista
                    pintarFotos()
                } else {
                    tvFotosVacio.text = "No se pudieron cargar las fotos"
                }
            }

            override fun onFailure(call: Call<List<FotoRutaResponse>>, t: Throwable) {
                if (isFinishing || isDestroyed) return
                progressFotos.visibility = View.GONE
                tvFotosVacio.text = "No se pudieron cargar las fotos. Revisa tu conexión."
            }
        })
    }

    private fun pintarFotos() {
        val densidad = resources.displayMetrics.density
        val lado = (112 * densidad).toInt()
        contenedorFotos.removeAllViews()
        fotos.forEach { foto ->
            val tarjeta = MaterialCardView(this).apply {
                layoutParams = LinearLayout.LayoutParams(lado, lado).apply { marginEnd = (8 * densidad).toInt() }
                radius = 16 * densidad
                cardElevation = 0f
                strokeWidth = 0
                isClickable = true
                isFocusable = true
                contentDescription = "Ver foto"
                setOnClickListener { verFoto(foto) }
            }
            val imagen = ImageView(this).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                scaleType = ImageView.ScaleType.CENTER_CROP
                load(foto.url) { crossfade(true) }
            }
            tarjeta.addView(imagen)
            contenedorFotos.addView(tarjeta)
        }
        scrollFotos.visibility = if (fotos.isEmpty()) View.GONE else View.VISIBLE
        tvFotosVacio.visibility = if (fotos.isEmpty()) View.VISIBLE else View.GONE
        tvFotosVacio.text = "Añade hasta $MAX_FOTOS fotos para recordar la ruta."
        tvTituloFotos.text = if (fotos.isEmpty()) "Fotos" else "Fotos (${fotos.size} de $MAX_FOTOS)"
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
            progressFotos.visibility = View.GONE
            pintarFotos()
            avisarSubida(uris.size - fallidas.size, fallidas, error, sobran)
            return
        }
        textoSubida = if (uris.size == 1) "Subiendo foto…" else "Subiendo ${posicion + 1} de ${uris.size}…"
        progressFotos.visibility = View.VISIBLE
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

    /** Foto en grande con la opción de eliminarla. */
    private fun verFoto(foto: FotoRutaResponse) {
        val imagen = ImageView(this).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            load(foto.url) { crossfade(true) }
        }
        MaterialAlertDialogBuilder(this)
            .setView(imagen)
            .setNegativeButton("Cerrar", null)
            .setPositiveButton("Eliminar") { _, _ -> confirmarBorrarFoto(foto) }
            .show()
            .marcarDestructivo()
    }

    private fun confirmarBorrarFoto(foto: FotoRutaResponse) {
        MaterialAlertDialogBuilder(this)
            .setTitle("¿Eliminar esta foto?")
            .setMessage("La foto se borrará de la ruta. Esta acción no se puede deshacer.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Eliminar") { _, _ -> borrarFoto(foto) }
            .show()
            .marcarDestructivo()
    }

    private fun borrarFoto(foto: FotoRutaResponse) {
        progressFotos.visibility = View.VISIBLE
        RetrofitClient.api.eliminarFotoRuta(token, ruta.id, foto.id).enqueue(object : Callback<Void> {
            override fun onResponse(call: Call<Void>, response: Response<Void>) {
                if (isFinishing || isDestroyed) return
                progressFotos.visibility = View.GONE
                if (response.isSuccessful) {
                    fotos = fotos.filter { it.id != foto.id }
                    pintarFotos()
                    Snackbar.make(rootView, "Foto eliminada", Snackbar.LENGTH_SHORT).show()
                } else {
                    errorDeRed("No se pudo eliminar la foto") { borrarFoto(foto) }
                }
            }

            override fun onFailure(call: Call<Void>, t: Throwable) {
                if (isFinishing || isDestroyed) return
                progressFotos.visibility = View.GONE
                errorDeRed("No se pudo eliminar la foto. Revisa tu conexión.") { borrarFoto(foto) }
            }
        })
    }

    private fun errorDeRed(mensaje: String, reintentar: () -> Unit) {
        Snackbar.make(rootView, mensaje, Snackbar.LENGTH_LONG)
            .setAction("Reintentar") { reintentar() }
            .show()
    }

    private fun setCargando(cargando: Boolean) {
        progressDetalle.visibility = if (cargando) View.VISIBLE else View.GONE
        topAppBar.menu.setGroupEnabled(0, !cargando)
    }
}

package com.example.trackifyandroidstudio

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import org.maplibre.android.maps.MapView
import com.google.android.material.color.MaterialColors
import kotlin.math.atan2
import kotlin.math.hypot
import com.google.android.material.R as M

/**
 * Mapa de una ruta a pantalla completa, para moverlo y hacer zoom con comodidad.
 * Se abre desde la vista previa del mapa en RutaDetalleActivity, o desde una de sus curvas o un récord, con ese punto ya elegido.
 * Al tocar la trazada sale a qué velocidad y con cuánta inclinación se pasó por ahí.
 */
class MapaRutaActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_RUTA_ID = "extra_ruta_id"
        private const val EXTRA_RUTA_NOMBRE = "extra_ruta_nombre"
        private const val EXTRA_PUNTO = "extra_punto"
        private const val EXTRA_MAXIMO = "extra_maximo"
        /** Lo que puede fallar el dedo. */
        private const val RADIO_TOQUE_DP = 32
        /** Del punto a su ficha: pegada, pasado su halo, o más lejos si ahí taparía la ruta. */
        private val DISTANCIAS_DP = listOf(24, 48, 80, 120, 160)

        /** [punto]: posición en recorridoDe() del que sale elegido al abrir. Si se viene de un récord, aún no se sabe: [maximo]. */
        fun intent(context: Context, rutaId: Long, nombre: String, punto: Int? = null, maximo: Maximo? = null): Intent =
            Intent(context, MapaRutaActivity::class.java)
                .putExtra(EXTRA_RUTA_ID, rutaId)
                .putExtra(EXTRA_RUTA_NOMBRE, nombre)
                .putExtra(EXTRA_PUNTO, punto ?: -1)
                .putExtra(EXTRA_MAXIMO, maximo?.name)
    }

    private lateinit var mapa: MapaRuta
    private lateinit var esqueleto: Esqueleto
    private lateinit var layoutVacio: View
    private lateinit var btnCentrar: View
    private lateinit var cardLeyenda: View
    private lateinit var tvAviso: TextView
    private lateinit var vistaMapa: MapView
    private lateinit var ficha: View
    private lateinit var flecha: View
    /** En vez de la flecha, cuando la ficha queda lejos o en diagonal. */
    private lateinit var linea: View

    private var rutaId = -1L
    private var puntos: List<PuntoResponse> = emptyList()
    /** Vacío si la ruta no se mueve del sitio: entonces no hay nada que tocar. */
    private var recorrido: List<PuntoKm> = emptyList()
    /** Posición en [recorrido] del punto elegido. Solo con los puntos ya cargados: hasta entonces, [porElegir] o [maximo]. */
    private var elegido: Int? = null
    /** El punto con el que se abre, si se viene de una curva. */
    private var porElegir: Int? = null
    /** El récord del que se viene: no se sabe dónde fue hasta que llegan los puntos. */
    private var maximo: Maximo? = null
    private var sitio: SitioFicha? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge() // el mapa se dibuja también detrás de las barras del sistema
        super.onCreate(savedInstanceState)
        MapaRutaHelper.inicializar(this) // antes de inflar el MapView
        setContentView(R.layout.activity_mapa_ruta)

        rutaId = intent.getLongExtra(EXTRA_RUTA_ID, -1L)
        if (rutaId == -1L) {
            finish()
            return
        }

        esqueleto = findViewById(R.id.esqueletoMapaCompleto)
        layoutVacio = findViewById(R.id.layoutMapaCompletoVacio)
        // Tapa el mapa del mundo, que se ve mientras no hay ruta
        layoutVacio.setBackgroundColor(MaterialColors.getColor(layoutVacio, M.attr.colorSurface))
        btnCentrar = findViewById(R.id.btnCentrarRuta)
        cardLeyenda = findViewById(R.id.cardLeyendaMapa)
        tvAviso = findViewById(R.id.tvAvisoMapa)
        ficha = findViewById(R.id.fichaPunto)
        flecha = findViewById(R.id.flechaPunto)
        linea = findViewById(R.id.lineaPunto)
        // Al recrearse la pantalla manda lo que hubiera elegido, no lo que traía al abrirse
        val inicial = savedInstanceState ?: intent.extras
        porElegir = inicial?.getInt(EXTRA_PUNTO, -1)?.takeIf { it >= 0 }
        maximo = inicial?.getString(EXTRA_MAXIMO)?.let(Maximo::valueOf)

        vistaMapa = findViewById(R.id.mapaCompleto)
        vistaMapa.contentDescription = "Mapa de ${intent.getStringExtra(EXTRA_RUTA_NOMBRE).orEmpty()}"
        findViewById<View>(R.id.btnVolverMapa).setOnClickListener { finish() }

        aplicarInsets()

        val panelInferior = findViewById<View>(R.id.panelInferiorMapa)
        mapa = MapaRuta(vistaMapa, this, interactivo = true) {
            // Del aviso para abajo, con algo de aire
            vistaMapa.height - panelInferior.top - tvAviso.top + (24 * resources.displayMetrics.density).toInt()
        }
        mapa.alTocar(::tocar)
        mapa.alMover { quieto -> if (quieto) buscarSitio() else colocarFicha() }
        btnCentrar.setOnClickListener { mapa.centrarEnRuta(puntos) }

        cargarTrazada()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(EXTRA_PUNTO, elegido ?: porElegir ?: -1)
        outState.putString(EXTRA_MAXIMO, maximo?.name)
    }

    // ---------- Tocar la ruta ----------

    private fun tocar(x: Float, y: Float) {
        if (recorrido.isEmpty()) return
        val sitios = mapa.enPantalla(recorrido.map { it.punto }) ?: return
        elegir(puntoTocado(sitios, recorrido.map { it.corte }, x, y, RADIO_TOQUE_DP * resources.displayMetrics.density))
    }

    /** Fuera de la ruta (null) se quita el que hubiera. */
    private fun elegir(punto: Int?) {
        elegido = punto
        val dato = punto?.let { recorrido[it] }
        mapa.marcarPunto(dato?.punto)
        tvAviso.visibility = if (dato == null) View.VISIBLE else View.INVISIBLE // sin moverse nada de sitio
        if (dato != null) {
            findViewById<TextView>(R.id.tvPuntoVelocidad).text = conUnidadPequena(Formato.velocidad(dato.punto.velocidad))
            findViewById<TextView>(R.id.tvPuntoInclinacion).text = Formato.gradosConLado(dato.punto.inclinacion, dato.punto.lado)
            findViewById<View>(R.id.puntoColor).pintarColorTumbada(dato.punto.inclinacion)
            findViewById<TextView>(R.id.tvPuntoKm).text = "km ${Formato.kilometro(dato.km)}"
            ficha.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        }
        sitio = null
        buscarSitio()
    }

    // ---------- Lo que va encima del mapa ----------

    /** Lo que se ve del mapa, de la barra de estado al aviso de abajo. */
    private fun zonaLibre(): Caja {
        val aire = 8 * resources.displayMetrics.density
        return Caja(
            aire, findViewById<View>(R.id.btnVolverMapa).top.toFloat(),
            vistaMapa.width - aire, panelInferior().top + tvAviso.top - aire
        )
    }

    private fun panelInferior() = findViewById<View>(R.id.panelInferiorMapa)

    /** Los botones, para no poner nada debajo. */
    private fun botones() = listOf(findViewById<View>(R.id.btnVolverMapa) to 0, btnCentrar to panelInferior().top)
        .map { (boton, bajada) ->
            Caja(
                boton.left.toFloat(), (boton.top + bajada).toFloat(), boton.right.toFloat(), (boton.bottom + bajada).toFloat()
            )
        }

    /** Con el mapa quieto, la ficha se pone donde no tape la ruta. Si donde está ya vale, no se mueve. */
    private fun buscarSitio() {
        val punto = elegido
        if (punto != null && vistaMapa.width > 0) {
            val dp = resources.displayMetrics.density
            val puntosEnPantalla = mapa.enPantalla(recorrido.map { it.punto }) ?: return
            val (x, y) = puntosEnPantalla[punto]
            sitio = sitioParaFicha(
                x, y, ficha.measuredWidth.toFloat(), ficha.measuredHeight.toFloat(),
                DISTANCIAS_DP.map { it * dp }, 10 * dp, zonaLibre(), botones(),
                puntosEnPantalla, recorrido.map { it.corte }, sitio
            )
        }
        colocarFicha()
    }

    /** Lleva la ficha con su punto. Si el punto se sale de la pantalla, se esconde con él. */
    private fun colocarFicha() {
        val punto = elegido?.let { mapa.enPantalla(listOf(recorrido[it].punto)) }?.single()
        val zona = zonaLibre()
        val visible = punto != null && punto.first in 0f..vistaMapa.width.toFloat() && punto.second in zona.arriba..zona.abajo
        listOf(ficha, flecha, linea).forEach { it.isVisible = visible }
        if (punto == null || !visible) return
        val dp = resources.displayMetrics.density
        val (x, y) = punto
        val ancho = ficha.measuredWidth.toFloat()
        val alto = ficha.measuredHeight.toFloat()
        // Con la letra muy grande puede no caber en ningún lado: a la derecha, sin salirse de la pantalla
        val puesto = sitio ?: SitioFicha(LadoFicha.DERECHA, DISTANCIAS_DP.first() * dp, -alto / 2)
        val izquierda = (x + puesto.dx).coerceIn(zona.izquierda, maxOf(zona.izquierda, zona.derecha - ancho))
        val arriba = (y + puesto.dy).coerceIn(zona.arriba, maxOf(zona.arriba, zona.abajo - alto))
        ficha.x = izquierda
        ficha.y = arriba

        // La flecha sale del borde que mira al punto, sin pasar de las esquinas redondas
        val esquina = 23 * dp
        val enAlto = y.coerceIn(arriba + esquina, maxOf(arriba + esquina, arriba + alto - esquina))
        val enAncho = x.coerceIn(izquierda + esquina, maxOf(izquierda + esquina, izquierda + ancho - esquina))
        val fuera = 4 * dp
        val (giro, flechaX, flechaY) = when (puesto.lado) {
            LadoFicha.DERECHA -> Triple(0f, izquierda - fuera, enAlto)
            LadoFicha.IZQUIERDA -> Triple(180f, izquierda + ancho + fuera, enAlto)
            LadoFicha.ABAJO -> Triple(90f, enAncho, arriba - fuera)
            LadoFicha.ARRIBA -> Triple(-90f, enAncho, arriba + alto + fuera)
        }
        flecha.rotation = giro
        flecha.x = flechaX - 5 * dp // la flecha mide 10 x 18
        flecha.y = flechaY - 9 * dp

        // Lejos o en diagonal, en vez de la flecha, una línea desde el borde hasta el halo del punto
        linea.isVisible = hypot(x - flechaX, y - flechaY) > 26 * dp
        flecha.isVisible = !linea.isVisible
        val curvatura = 5 * dp // la esquina es redonda: la línea empieza un poco por dentro
        val desdeX = x.coerceIn(izquierda + curvatura, izquierda + ancho - curvatura)
        val desdeY = y.coerceIn(arriba + curvatura, arriba + alto - curvatura)
        val largo = hypot(x - desdeX, y - desdeY) - 14 * dp
        linea.pivotX = 0f
        linea.pivotY = dp
        linea.scaleX = (largo / dp).coerceAtLeast(0f) // mide 1dp de largo
        linea.rotation = Math.toDegrees(atan2(y - desdeY, x - desdeX).toDouble()).toFloat()
        linea.x = desdeX
        linea.y = desdeY - dp
    }

    /** La barra de arriba y los controles de abajo no se meten bajo las barras del sistema. */
    private fun aplicarInsets() {
        val barraSuperior = findViewById<View>(R.id.btnVolverMapa)
        val margenSuperior = (barraSuperior.layoutParams as ViewGroup.MarginLayoutParams).topMargin
        ViewCompat.setOnApplyWindowInsetsListener(barraSuperior) { view, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updateLayoutParams<ViewGroup.MarginLayoutParams> { topMargin = margenSuperior + barras.top }
            insets
        }

        val panelInferior = findViewById<View>(R.id.panelInferiorMapa)
        val paddingInferior = panelInferior.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(panelInferior) { view, insets ->
            val barras = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(bottom = paddingInferior + barras.bottom)
            insets
        }
    }

    private fun cargarTrazada() {
        val token = SessionManager(this).obtenerToken() ?: ""
        esqueleto.mostrar()
        layoutVacio.visibility = View.GONE
        findViewById<View>(R.id.tvAtribucionCompleto).isVisible = true
        btnCentrar.isVisible = false

        PuntosRuta.pedir("Bearer $token", rutaId) { recibidos ->
            if (isFinishing || isDestroyed) return@pedir
            esqueleto.ocultar()
            if (recibidos == null) {
                mostrarVacio("No se pudo cargar el mapa", reintentar = true)
                return@pedir
            }
            puntos = MapaRutaHelper.puntosValidos(recibidos)
            if (puntos.isEmpty()) {
                mostrarVacio("Esta ruta no tiene datos GPS", reintentar = false)
                return@pedir
            }
            cardLeyenda.visibility = View.VISIBLE
            btnCentrar.isVisible = true
            recorrido = recorridoDe(recibidos)
            tvAviso.isVisible = recorrido.isNotEmpty()
            mapa.pintarTrazada(recibidos)
            // Si se viene de una curva o de un récord, el mapa se abre ahí
            val punto = maximo?.let { puntoMaximo(recorrido, it) } ?: porElegir?.takeIf { it in recorrido.indices }
            maximo = null
            porElegir = null
            if (punto != null) {
                elegir(punto)
                mapa.irA(recorrido[punto].punto)
            }
        }
    }

    private fun mostrarVacio(mensaje: String, reintentar: Boolean) {
        cardLeyenda.visibility = View.GONE
        findViewById<View>(R.id.tvAtribucionCompleto).isVisible = false // no se ve ningún mapa
        if (reintentar) {
            layoutVacio.pintarEstado(R.drawable.ic_cloud_off, mensaje, "Comprueba tu conexión a internet.", "Reintentar") { cargarTrazada() }
        } else {
            layoutVacio.pintarEstado(R.drawable.ic_routes, mensaje, "No hay recorrido que dibujar.", "Volver") { finish() }
        }
    }
}

package com.example.trackifyandroidstudio

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.google.android.material.button.MaterialButton
import kotlin.concurrent.thread

/** Encuadrar la foto de perfil: el círculo no se mueve, se mueve la foto. Se abre desde [SelectorFotoPerfil]. */
class RecorteFotoActivity : AppCompatActivity() {

    companion object {
        /** La foto no se pudo abrir o guardar. */
        const val RESULT_ERROR = RESULT_FIRST_USER
        private const val TAMANIO_PX = 512
        private const val LADO_MAX_PX = 1600
        private const val ESTADO_GIROS = "giros"
        private const val ESTADO_ENCUADRE = "encuadre"

        /** Con RESULT_OK devuelve en `data` la foto ya recortada y guardada en la app. */
        fun intent(context: Context, foto: Uri): Intent =
            Intent(context, RecorteFotoActivity::class.java).setData(foto)
    }

    private lateinit var recorte: RecorteFotoView
    private lateinit var btnGirar: MaterialButton
    private lateinit var btnUsar: MaterialButton
    private lateinit var progress: View
    private var giros = 0
    private var encuadrePrevio: FloatArray? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        // Fondo negro en los dos temas: los iconos del sistema van siempre en blanco
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_recorte_foto)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootRecorte)) { vista, insets ->
            val barras = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            vista.updatePadding(barras.left, barras.top, barras.right, barras.bottom)
            insets
        }

        recorte = findViewById(R.id.recorteFoto)
        btnGirar = findViewById(R.id.btnGirarFoto)
        btnUsar = findViewById(R.id.btnUsarFoto)
        progress = findViewById(R.id.progressRecorte)
        giros = savedInstanceState?.getInt(ESTADO_GIROS) ?: 0
        encuadrePrevio = savedInstanceState?.getFloatArray(ESTADO_ENCUADRE)

        findViewById<View>(R.id.btnVolverRecorte).setOnClickListener { finish() }
        findViewById<View>(R.id.btnCancelarRecorte).setOnClickListener { finish() }
        btnGirar.setOnClickListener {
            giros = (giros + 1) % 4
            recorte.girar()
        }
        btnUsar.setOnClickListener { usar() }
        cargar()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(ESTADO_GIROS, giros)
        val encuadre = recorte.encuadre?.let { floatArrayOf(it.zoom, it.centroX, it.centroY) } ?: encuadrePrevio
        outState.putFloatArray(ESTADO_ENCUADRE, encuadre)
    }

    private fun cargar() {
        val uri = intent.data ?: return fallar()
        val contexto = applicationContext
        thread {
            val foto = try {
                SubidaFotos.leer(contexto, uri, LADO_MAX_PX)
            } catch (_: Exception) {
                null
            }
            runOnUiThread {
                if (!isFinishing && !isDestroyed) if (foto == null) fallar() else mostrar(foto)
            }
        }
    }

    private fun mostrar(foto: Bitmap) {
        recorte.ponerFoto(foto)
        // Al girar el móvil se rehace la pantalla: se deja la foto como estaba
        repeat(giros) { recorte.girar() }
        encuadrePrevio?.let { (zoom, x, y) -> recorte.encuadre?.colocar(zoom, x, y) }
        progress.isVisible = false
        btnGirar.isEnabled = true
        btnUsar.isEnabled = true
    }

    private fun usar() {
        val guardada = recorte.recortar(TAMANIO_PX)?.let { FotoPerfilHelper.guardarRecorte(this, it) } ?: return fallar()
        setResult(RESULT_OK, Intent().setData(Uri.parse(guardada)))
        finish()
    }

    private fun fallar() {
        setResult(RESULT_ERROR)
        finish()
    }
}

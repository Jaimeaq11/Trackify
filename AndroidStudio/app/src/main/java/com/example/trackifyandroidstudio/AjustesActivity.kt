package com.example.trackifyandroidstudio

import android.widget.TextView
import com.google.android.material.color.MaterialColors
import com.google.android.material.R as M
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.materialswitch.MaterialSwitch

/** Ajustes: apariencia, grabación y las pantallas de Comunidad, Cuenta y Acerca de. Se llega con el ⚙️ de Perfil. */
class AjustesActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ajustes)
        prepararPantalla(findViewById(R.id.contenidoPantalla))

        prepararInterruptor(R.id.rowModoOscuro, R.id.switchModoOscuro, Ajustes.modoOscuro(this)) {
            Ajustes.guardarModoOscuro(this, it)
        }
        prepararInterruptor(R.id.rowPantallaEncendida, R.id.switchPantallaEncendida, Ajustes.pantallaEncendida(this)) {
            Ajustes.guardarPantallaEncendida(this, it)
        }
        findViewById<View>(R.id.rowPermisos).setOnClickListener {
            // Si está en rojo y en la ficha de la app no se puede quitar, se va a donde sí
            if (AhorroBateria.activo(this) && AhorroBateria.seQuitaEnLista) AhorroBateria.abrirAjuste(this)
            else AhorroBateria.abrirAjustesApp(this)
        }
        abrirCon(R.id.rowComunidad) { Intent(this, AjustesComunidadActivity::class.java) }
        abrirCon(R.id.rowCuenta) { Intent(this, CuentaActivity::class.java) }
        abrirCon(R.id.rowAcercaDe) { Intent(this, AcercaDeActivity::class.java) }
        findViewById<TextView>(R.id.tvResumenAcercaDe).text = "Versión ${BuildConfig.VERSION_NAME}, privacidad y normas"
    }

    // Al volver de los ajustes de Android puede haber cambiado
    override fun onResume() {
        super.onResume()
        pintarBateria()
        AhorroBateria.comprobarAlVolver(findViewById(R.id.contenidoPantalla)) { pintarBateria() }
    }

    private fun pintarBateria() {
        val sinAhorro = !AhorroBateria.activo(this)
        findViewById<TextView>(R.id.tvEstadoBateria).apply {
            text = if (sinAhorro) "Sin límites: puede grabar con la pantalla apagada" else "Con ahorro de batería: la ruta se puede cortar"
            setTextColor(MaterialColors.getColor(this, if (sinAhorro) M.attr.colorOnSurfaceVariant else androidx.appcompat.R.attr.colorError))
        }
    }

    private fun abrirCon(fila: Int, pantalla: () -> Intent) =
        findViewById<View>(fila).setOnClickListener { startActivity(pantalla()) }

    /** Fila con interruptor: se cambia tocando cualquier parte de ella. */
    private fun prepararInterruptor(fila: Int, interruptor: Int, valor: Boolean, alCambiar: (Boolean) -> Unit) {
        val vista = findViewById<MaterialSwitch>(interruptor)
        vista.isSaveEnabled = false // manda lo guardado en Ajustes, no el estado de la vista
        vista.isChecked = valor
        findViewById<View>(fila).setOnClickListener {
            vista.toggle()
            alCambiar(vista.isChecked)
        }
    }
}

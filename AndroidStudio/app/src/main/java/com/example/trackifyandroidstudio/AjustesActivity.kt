package com.example.trackifyandroidstudio

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.materialswitch.MaterialSwitch

/** Ajustes: apariencia, grabación y las pantallas de Cuenta y Acerca de. Se llega con el ⚙️ de Perfil. */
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
        abrirCon(R.id.rowPermisos) {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        }
        abrirCon(R.id.rowCuenta) { Intent(this, CuentaActivity::class.java) }
        abrirCon(R.id.rowAcercaDe) { Intent(this, AcercaDeActivity::class.java) }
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

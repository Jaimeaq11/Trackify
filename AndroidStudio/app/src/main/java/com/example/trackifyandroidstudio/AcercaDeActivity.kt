package com.example.trackifyandroidstudio

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Acerca de (Ajustes › Acerca de): versión y política de privacidad. */
class AcercaDeActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_acerca_de)
        prepararPantalla(findViewById(R.id.contenidoPantalla))

        findViewById<TextView>(R.id.tvVersion).text = BuildConfig.VERSION_NAME
        findViewById<View>(R.id.rowPrivacidad).setOnClickListener { abrirWeb("privacidad") }
    }
}

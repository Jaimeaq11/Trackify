package com.example.trackifyandroidstudio

import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible

/** Lo que dice tu perfil cuando no has publicado nada. */
const val SIN_PUBLICADAS = "Las rutas que guardes saldrán aquí, menos las que marques como «Solo yo»."

/** Rellena cabecera_perfil.xml. Seguidores y seguidos se abren si se pueden ver. */
fun View.pintarCabecera(perfil: Perfil, alTocarRutas: (() -> Unit)?) {
    pintarPersona(perfil.nombre?.takeIf { it.isNotBlank() } ?: perfil.nombreUsuario, perfil.pais, perfil.biografia, perfil.fotoURL)

    fun cifra(id: Int, nombre: String, valor: Long, alTocar: (() -> Unit)?) = findViewById<View>(id).run {
        findViewById<TextView>(R.id.tvCifraNombre).text = nombre
        findViewById<TextView>(R.id.tvCifraValor).text = Formato.miles(valor)
        contentDescription = "$nombre, $valor"
        if (alTocar == null) setOnClickListener(null) else setOnClickListener { alTocar() }
        isClickable = alTocar != null
    }
    fun lista(que: ListaMoterosActivity.Que): (() -> Unit)? =
        if (perfil.puedeVer) ({ context.startActivity(ListaMoterosActivity.intent(context, que, perfil.nombreUsuario)) }) else null
    findViewById<View>(R.id.filaComunidad).isVisible = true
    cifra(R.id.cifraPublicadas, "Rutas", perfil.rutas, alTocarRutas)
    cifra(R.id.cifraSeguidores, "Seguidores", perfil.seguidores, lista(ListaMoterosActivity.Que.SEGUIDORES))
    cifra(R.id.cifraSeguidos, "Seguidos", perfil.seguidos, lista(ListaMoterosActivity.Que.SEGUIDOS))
}

/** La misma cabecera sin tocar las cifras: lo que se sabe de uno mismo sin preguntar a la comunidad. */
fun View.pintarPersona(nombre: String, pais: String?, biografia: String?, fotoURL: String?) {
    findViewById<View>(R.id.avatarPerfil).apply {
        pintarAvatar(nombre, nombre, fotoURL)
        findViewById<TextView>(R.id.tvAvatarInicial).textSize = 32f
    }
    findViewById<TextView>(R.id.tvPerfilNombre).text = nombreYPais(nombre, pais)
    findViewById<TextView>(R.id.tvPerfilBio).apply {
        text = biografia
        isVisible = !biografia.isNullOrBlank()
    }
}

/** "Jaime · España", o solo el nombre. */
fun nombreYPais(nombre: String, pais: String?) = listOfNotNull(nombre, pais?.takeIf { it.isNotBlank() }).joinToString(" · ")

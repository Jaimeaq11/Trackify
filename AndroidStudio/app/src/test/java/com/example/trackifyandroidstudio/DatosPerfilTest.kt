package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Test

class DatosPerfilTest {

    private val antes = DatosPerfil("Pedro", "España", "La de antes", "foto1")

    @Test
    fun loCambiadoEnLaWebNoSePisaAlCambiarSoloElNombre() {
        val servidor = DatosPerfil("Pedro", "Portugal", "La de la web", "foto2")
        val escrito = antes.copy(nombre = "Pedro X")
        assertEquals(DatosPerfil("Pedro X", "Portugal", "La de la web", "foto2"), escrito.conLoDelServidor(antes, servidor))
    }

    @Test
    fun siSeCambiaLoMismoEnLosDosSitiosQuedaLoDelMovil() {
        val servidor = antes.copy(nombre = "Pedro web", biografia = "La de la web", pais = "Francia", fotoURL = "foto2")
        val escrito = DatosPerfil("Pedro móvil", "Italia", "", "foto3")
        assertEquals(escrito, escrito.conLoDelServidor(antes, servidor))
    }
}

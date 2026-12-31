package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComunidadTest {

    @Test
    fun nombresDeUsuarioQueValen() = listOf("ana", "ana_rutas", "a.b.1", "x".repeat(20)).forEach { assertNull(it, errorNombreUsuario(it)) }

    @Test
    fun nombresDeUsuarioQueNoValen() =
        listOf("", "an", "x".repeat(21), "josé", "ana rutas", "ana-rutas", "@ana").forEach { assertNotNull(it, errorNombreUsuario(it)) }

    @Test
    fun porQueNoValeUnNombreDeUsuario() {
        assertEquals("Al menos 3 caracteres", errorNombreUsuario("an"))
        assertEquals("Como mucho 20 caracteres", errorNombreUsuario("x".repeat(21)))
    }

    @Test
    fun soloEstaActivoSiPuedeUsarla() {
        val dentro = Estado(dentro = true, "ana", publica = false, suspendido = false, normasPendientes = false, solicitudes = 0)
        assertTrue(dentro.activo)
        assertFalse(dentro.copy(dentro = false).activo)
        assertFalse(dentro.copy(suspendido = true).activo)
        assertFalse(dentro.copy(normasPendientes = true).activo)
    }

    @Test
    fun siSeEntroConOtrosDatosSeCorrigen() {
        val estado = Estado(dentro = true, "ana", publica = true, suspendido = false, normasPendientes = false, solicitudes = 0)
        assertEquals(emptyList<Correccion>(), estado.correcciones("ana", publica = true))
        assertEquals(listOf(Correccion.PRIVACIDAD), estado.correcciones("ana", publica = false))
        assertEquals(listOf(Correccion.NOMBRE), estado.correcciones("ana2", publica = true))
        assertEquals(listOf(Correccion.PRIVACIDAD, Correccion.NOMBRE), estado.correcciones("ana2", publica = false))
        // Sin un nombre comprobado se deja el que tiene
        assertEquals(listOf(Correccion.PRIVACIDAD), estado.correcciones(null, publica = false))
    }

    @Test
    fun losMensajesDelNombreDeUsuarioVanBajoSuCampo() {
        assertTrue(esDelNombreUsuario("Ese nombre de usuario ya está cogido"))
        assertFalse(esDelNombreUsuario("Tienes que tener 16 años o más"))
    }

    @Test
    fun loQueSeOcultaAlrededor() {
        assertEquals("500 m", Formato.alrededor(500))
        assertEquals("1 km", Formato.alrededor(1000))
        assertEquals("1,5 km", Formato.alrededor(1500))
    }

    @Test
    fun siSoloCambiaElMeGustaNoSeRepintaLaTarjeta() {
        val ruta = publicacion(1)
        assertTrue(soloCambiaElMeGusta(ruta, ruta.conMeGustaCambiado()))
        assertTrue(soloCambiaElMeGusta(ruta, ruta.copy(meGusta = 9)))
        assertFalse(soloCambiaElMeGusta(ruta, ruta.copy(nombre = "Otro nombre")))
        assertFalse(soloCambiaElMeGusta(ruta, ruta.conMeGustaCambiado().copy(trazada = "")))
    }

    @Test
    fun elCandadoSoloSaleDentroYEnLasQueNoEstanPublicadas() {
        val ruta = RutaResponse(1, "Ruta", null, "2020-12-28", null, null, 30.0, 600, 90.0, 35.0)
        assertTrue(ruta.copy(publicada = false).soloLaVesTu(enComunidad = true))
        assertFalse(ruta.copy(publicada = true).soloLaVesTu(enComunidad = true))
        assertFalse("un servidor antiguo no lo dice", ruta.soloLaVesTu(enComunidad = true))
        listOf(true, false, null).forEach { assertFalse(ruta.copy(publicada = it).soloLaVesTu(enComunidad = false)) }
    }

    private val ana = Motero("ana", "Ana", null, Relacion.SIGUIENDO)

    private fun publicacion(id: Long, meGusta: Long = 2, mio: Boolean = false, izquierda: Double? = 35.2, derecha: Double? = 38.1) =
        PublicacionVista(id, ana, "Ruta", null, "2020-12-28", 30, "Honda CBR", izquierda, derecha, null, emptyList(), meGusta, mio)

    private fun perfil(publica: Boolean, relacion: Relacion) =
        Perfil("ana", "Ana", null, null, null, 1, 5, 3, publica, relacion, puedeVer = publica)

    @Test
    fun meGusta_cambiaElCorazonYLaCuenta() {
        val con = publicacion(1).conMeGustaCambiado()
        assertEquals(true to 3L, con.meGustaAMi to con.meGusta)
        assertEquals(publicacion(1), con.conMeGustaCambiado())
        assertEquals(0L, publicacion(1, meGusta = 0, mio = true).conMeGustaCambiado().meGusta)
    }

    @Test
    fun seguir_aUnaPrivadaSoloSePide() {
        assertEquals(Relacion.SIGUIENDO to 6L, perfil(true, Relacion.NINGUNA).alSeguir().let { it.relacion to it.seguidores })
        assertEquals(Relacion.SOLICITADO to 5L, perfil(false, Relacion.NINGUNA).alSeguir().let { it.relacion to it.seguidores })
    }

    @Test
    fun dejarDeSeguir_cancelarUnaSolicitudNoRestaSeguidores() {
        assertEquals(Relacion.NINGUNA to 4L, perfil(true, Relacion.SIGUIENDO).alDejarDeSeguir().let { it.relacion to it.seguidores })
        assertEquals(Relacion.NINGUNA to 5L, perfil(false, Relacion.SOLICITADO).alDejarDeSeguir().let { it.relacion to it.seguidores })
    }

    @Test
    fun juntar_noRepiteLaMismaPublicacion() {
        assertEquals(listOf(3L, 2L, 1L), juntar(listOf(publicacion(3), publicacion(2)), listOf(publicacion(2), publicacion(1))).map { it.id })
    }

    @Test
    fun loDenunciado_desapareceDeLasListas() {
        Comunidad.quitar(77)
        assertEquals(listOf(1L), Comunidad.alDia(listOf(publicacion(77), publicacion(1))).map { it.id })
    }

    @Test
    fun textosDeLaTarjeta() {
        assertEquals("28 dic 2020 · Honda CBR", publicacion(1).diaYMoto())
        assertEquals("← 35,2°   38,1° →", publicacion(1).inclinaciones())
        assertEquals("38,1° →", publicacion(1, izquierda = null).inclinaciones())
        assertEquals(null, publicacion(1, izquierda = null, derecha = null).inclinaciones())
    }
}

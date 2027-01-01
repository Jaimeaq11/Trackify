package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Quién ve una ruta: que ninguna se publique sin que su dueño lo haya elegido o visto. */
class VisibilidadTest {

    private val todos = Visibilidad(publicar = true, ensenarInclinacion = true)
    private val soloYo = Visibilidad(publicar = false, ensenarInclinacion = true)

    @Test
    fun elTextoDependeDeLaCuenta() {
        assertEquals("Todos", todos.texto(cuentaPublica = true))
        assertEquals("Seguidores", todos.texto(cuentaPublica = false))
        assertEquals("Solo yo", soloYo.texto(cuentaPublica = true))
        assertEquals("Solo yo", soloYo.texto(cuentaPublica = false))
    }

    // ---------- Al guardar ----------

    @Test
    fun fueraDeLaComunidadNuncaSePublica() {
        assertFalse(visibilidadInicial(false, null, todos).publicar)
        assertFalse(visibilidadInicial(false, todos, todos).publicar)
    }

    @Test
    fun loElegidoGanaALoQueSalePorDefecto() {
        assertFalse(visibilidadInicial(true, soloYo, todos).publicar)
        assertEquals(todos, visibilidadInicial(true, todos, soloYo))
        assertEquals(todos, visibilidadInicial(true, null, todos))
    }

    @Test
    fun unaRutaEmpezadaConOtraCuentaNoSePublicaSiNoSeElige() {
        assertFalse(visibilidadAlGuardar(true, null, todos, esDeLaCuenta = false).publicar)
        // Lo que eligió la otra cuenta tampoco vale
        assertFalse(visibilidadAlGuardar(true, todos, todos, esDeLaCuenta = false).publicar)
        assertEquals(todos, visibilidadAlGuardar(true, null, todos, esDeLaCuenta = true))
        assertFalse(visibilidadAlGuardar(true, soloYo, todos, esDeLaCuenta = true).publicar)
    }

    @Test
    fun loQueSalePorDefectoSeLeeComoSeGuardo() {
        for (v in listOf(todos, soloYo, Visibilidad(true, false), Visibilidad(false, false))) {
            assertEquals(v, visibilidadDesdeTexto(v.aTexto()))
        }
        assertEquals(null, visibilidadDesdeTexto(null))
        assertEquals(null, visibilidadDesdeTexto("algo raro"))
    }

    @Test
    fun elMensajeDiceSiSeVaAPublicar() {
        assertEquals("Ruta guardada en el móvil. Se subirá y se publicará sola con internet.", textoGuardadaEnElMovil(publicar = true))
        assertEquals("Ruta guardada en el móvil. Se subirá sola con internet.", textoGuardadaEnElMovil(publicar = false))
        assertEquals("Ruta guardada. Se publicará sola con internet.", textoPorTerminar(faltanFotos = false, publicar = true))
        assertEquals("Ruta guardada. Las fotos que faltan se subirán solas.", textoPorTerminar(faltanFotos = true, publicar = false))
        assertEquals(
            "Ruta guardada. Se publicará sola al subir las fotos.",
            textoPorTerminar(faltanFotos = true, publicar = true)
        )
    }

    // ---------- Al editar ----------

    private val porDefecto = Visibilidad(publicar = true, ensenarInclinacion = false)
    private fun enCola(publicar: Boolean, retirar: Boolean = false, noPublicada: Boolean = false) = RutaPendiente(
        "a", "yo@test.com", "Ruta", "2026-12-27", "10:00:00", 1.0, idServidor = 7,
        publicar = publicar, ensenarInclinacion = true, retirar = retirar, noPublicada = noPublicada
    )

    @Test
    fun alEditarUnaSinPublicarSaleSoloYoAunquePorDefectoSePublique() {
        assertEquals(Visibilidad(false, false), visibilidadAlEditar(Publicada(false), null, porDefecto))
    }

    @Test
    fun alEditarUnaPublicadaSaleComoEsta() {
        assertEquals(Visibilidad(true, true), visibilidadAlEditar(Publicada(true, true), null, porDefecto))
        assertEquals(Visibilidad(true, false), visibilidadAlEditar(Publicada(true, false), null, porDefecto))
    }

    @Test
    fun alEditarCuentaLoQueEsperaInternet() {
        assertTrue(visibilidadAlEditar(Publicada(false), enCola(publicar = true), porDefecto).publicar)
        assertFalse(visibilidadAlEditar(Publicada(true, true), enCola(publicar = false, retirar = true), porDefecto).publicar)
        assertFalse(visibilidadAlEditar(Publicada(false), enCola(publicar = true, noPublicada = true), porDefecto).publicar)
    }

    @Test
    fun conSoloYoLaInclinacionNoEsUnCambio() {
        assertFalse(Visibilidad(false, true).distintaDe(Visibilidad(false, false)))
        assertTrue(Visibilidad(true, true).distintaDe(Visibilidad(true, false)))
        assertTrue(todos.distintaDe(soloYo))
    }

    // ---------- La de las rutas nuevas, entre el móvil y la cuenta ----------

    @Test
    fun enUnMovilNuevoValeLaDeLaCuenta() {
        assertFalse(mandaLaDelMovil(servidor = soloYo, movil = null, sinSubir = false))
        assertFalse(mandaLaDelMovil(servidor = soloYo, movil = todos, sinSubir = false)) // se cambió en otro móvil
        assertFalse(mandaLaDelMovil(servidor = null, movil = null, sinSubir = false))
    }

    @Test
    fun loElegidoSinConexionNoLoPisaElServidor() {
        assertTrue(mandaLaDelMovil(servidor = todos, movil = soloYo, sinSubir = true))
        assertTrue(mandaLaDelMovil(servidor = null, movil = soloYo, sinSubir = false)) // elegida antes de que se guardara allí
    }
}

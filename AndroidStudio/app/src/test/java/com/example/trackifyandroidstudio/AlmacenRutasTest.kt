package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Rutas guardadas sin conexión: que no se pierdan, no se dupliquen y se borren al subirse. */
class AlmacenRutasTest {

    @get:Rule val carpeta = TemporaryFolder()
    private val almacen by lazy { AlmacenRutas(File(carpeta.root, "rutas")) }

    private fun ruta(clave: String, fecha: String = "2026-12-27", hora: String = "10:00:00") = NuevaRutaRequest(
        nombre = "Ruta $clave", descripcion = "", fecha = fecha, horaInicio = hora, horaFin = "11:00:00",
        distanciaKm = 34.2, duracionSegundos = 3600, duracionTotalSegundos = 3600, velocidadMaxima = 90.0,
        inclinacionMaxima = 30.0, inclinacionMaxIzquierda = 30.0, inclinacionMaxDerecha = 20.0, origen = "MOVIL",
        puntos = listOf(PuntoRequest(37.0, -6.9, 60.0, 12.0, "2026-12-27T10:00:00", "IZQUIERDA")), motoId = 3,
        claveSubida = clave
    )

    private fun conFotos(clave: String, cuantas: Int) {
        repeat(cuantas) { almacen.ficheroFoto(clave, it).writeText("foto $it") }
        almacen.guardar(ruta(clave), "yo@test.com")
    }

    /** Servidor de mentira que apunta lo que recibe. */
    private class Servidor : ServidorRutas {
        val rutas = mutableListOf<String>()
        val fotos = mutableListOf<String>()
        var alGuardar: (NuevaRutaRequest) -> Respuesta = { Respuesta.Bien(7) }
        var alSubirFoto: (String) -> Respuesta = { Respuesta.Bien() }
        override fun guardar(ruta: NuevaRutaRequest): Respuesta {
            rutas += ruta.nombre
            return alGuardar(ruta)
        }
        override fun cuantasFotos(id: Long): Int? = fotos.size
        override fun subirFoto(id: Long, foto: File): Respuesta {
            val texto = foto.readText()
            return alSubirFoto(texto).also { if (it is Respuesta.Bien) fotos += texto }
        }
    }

    @Test
    fun laRutaVuelveIgualQueSeGuardo() {
        almacen.guardar(ruta("a"), "Yo@Test.com")
        assertEquals(ruta("a"), almacen.ruta("a"))
        assertEquals("Ruta a", almacen.de("yo@test.com").single().nombre)
    }

    @Test
    fun cadaCuentaVeSoloLasSuyasYPorOrden() {
        almacen.guardar(ruta("tarde", hora = "18:00:00"), "yo@test.com")
        almacen.guardar(ruta("antes"), "yo@test.com")
        almacen.guardar(ruta("otra"), "otro@test.com")
        assertEquals(listOf("antes", "tarde"), almacen.de("yo@test.com").map { it.clave })
    }

    @Test
    fun unaFichaRotaNoImpideVerLasDemas() {
        almacen.guardar(ruta("a"), "yo@test.com")
        File(carpeta.root, "rutas/rota.json").writeText("{\"clave\":")
        assertEquals(1, almacen.de("yo@test.com").size)
    }

    @Test
    fun alSubirseSeBorraConSusFotos() {
        conFotos("a", 2)
        val servidor = Servidor()
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertEquals(listOf("foto 0", "foto 1"), servidor.fotos)
        assertEquals(0, File(carpeta.root, "rutas").listFiles()!!.size)
    }

    @Test
    fun sinRedSigueEnElMovil() {
        conFotos("a", 1)
        val servidor = Servidor().apply { alGuardar = { Respuesta.Reintentar } }
        assertTrue(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertEquals(ruta("a"), almacen.ruta("a"))
        assertEquals(1, almacen.fotos("a").size)
    }

    @Test
    fun siFallaUnaFotoNoSeVuelveASubirLaRuta() {
        conFotos("a", 3)
        val servidor = Servidor().apply { alSubirFoto = { if (it == "foto 1") Respuesta.Reintentar else Respuesta.Bien() } }
        val subida = SubidaPendientes(almacen, servidor)
        assertTrue(subida.subir("yo@test.com"))
        assertEquals(7L, almacen.de("yo@test.com").single().idServidor)

        servidor.alSubirFoto = { Respuesta.Bien() }
        assertFalse(subida.subir("yo@test.com"))
        assertEquals(1, servidor.rutas.size)
        assertEquals(listOf("foto 0", "foto 1", "foto 2"), servidor.fotos)
    }

    @Test
    fun unaFotoQueLlegoSinRespuestaNoSeRepite() {
        conFotos("a", 2)
        val servidor = Servidor()
        servidor.alSubirFoto = { servidor.fotos += it; Respuesta.Reintentar } // llega, pero se corta al contestar
        val subida = SubidaPendientes(almacen, servidor)
        assertTrue(subida.subir("yo@test.com"))
        servidor.alSubirFoto = { Respuesta.Bien() }
        assertFalse(subida.subir("yo@test.com"))
        assertEquals(listOf("foto 0", "foto 1"), servidor.fotos)
    }

    @Test
    fun unaRechazadaNoSeReintentaNiFrenaALasDemas() {
        almacen.guardar(ruta("mala"), "yo@test.com")
        almacen.guardar(ruta("buena", hora = "12:00:00"), "yo@test.com")
        val servidor = Servidor().apply {
            alGuardar = { if (it.nombre == "Ruta mala") Respuesta.Rechazada else Respuesta.Bien(8) }
        }
        val subida = SubidaPendientes(almacen, servidor)
        assertFalse(subida.subir("yo@test.com"))
        subida.subir("yo@test.com")
        assertEquals(listOf("Ruta mala", "Ruta buena"), servidor.rutas)
        assertTrue(almacen.de("yo@test.com").single().rechazada)
    }

    @Test
    fun conLaSesionCaducadaEsperaAQueVuelvaAEntrar() {
        almacen.guardar(ruta("a"), "yo@test.com")
        val servidor = Servidor().apply { alGuardar = { Respuesta.SinSesion } }
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertFalse(almacen.de("yo@test.com").single().rechazada)
    }

    @Test
    fun siSeBorraMientrasSeSubeNoVuelveAAparecer() {
        almacen.guardar(ruta("a"), "yo@test.com")
        val servidor = Servidor().apply { alGuardar = { almacen.borrar("a"); Respuesta.Rechazada } }
        SubidaPendientes(almacen, servidor).subir("yo@test.com")
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun losCodigosDelServidor() {
        assertEquals(Respuesta.Bien(), Respuesta.de(200))
        assertEquals(Respuesta.SinSesion, Respuesta.de(401))
        assertEquals(Respuesta.Reintentar, Respuesta.de(503))
        assertEquals(Respuesta.Rechazada, Respuesta.de(400))
    }

    @Test
    fun laClaveSoloCambiaSiCambiaLaRuta() {
        val clave = claveDeSubida("Yo@test.com", 1000, 5000, 30)
        assertEquals(clave, claveDeSubida("yo@test.com", 1000, 5000, 30))
        assertNotEquals(clave, claveDeSubida("yo@test.com", 1000, 9000, 60)) // siguió grabando
        assertEquals(36, clave.length)
    }

    @Test
    fun elAvisoDeRutas() {
        almacen.guardar(ruta("a"), "yo@test.com")
        val una = almacen.de("yo@test.com").single()
        assertNull(textoPendientes(emptyList()))
        assertEquals("1 ruta sin subir" to "Se subirá sola con internet", textoPendientes(listOf(una)))
        assertEquals("2 rutas sin subir", textoPendientes(listOf(una, una))!!.first)
        assertEquals("Fotos sin subir", textoPendientes(listOf(una.copy(idServidor = 7)))!!.first)
        assertEquals("1 ruta no se ha podido subir", textoPendientes(listOf(una.copy(rechazada = true)))!!.first)
    }
}

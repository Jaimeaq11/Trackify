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

    private fun conFotos(clave: String, cuantas: Int, visibilidad: Visibilidad? = null) {
        repeat(cuantas) { almacen.guardarFoto(clave, it, "foto $it".toByteArray()) }
        almacen.guardar(ruta(clave), "yo@test.com", visibilidad = visibilidad)
    }

    /** Servidor de mentira que apunta lo que recibe. */
    private class Servidor : ServidorRutas {
        val rutas = mutableListOf<String>()
        val fotos = mutableListOf<String>()
        /** Todo lo que se le pide, en orden. */
        val pasos = mutableListOf<String>()
        /** La ruta y si se enseña la inclinación, de cada vez que se publica. */
        val publicadas = mutableListOf<Pair<Long, Boolean>>()
        var alPublicar: () -> Respuesta = { Respuesta.Bien() }
        var alGuardar: (NuevaRutaRequest) -> Respuesta = { Respuesta.Bien(7) }
        var alSubirFoto: (String) -> Respuesta = { Respuesta.Bien() }
        override fun guardar(ruta: NuevaRutaRequest): Respuesta {
            pasos += "ruta"
            rutas += ruta.nombre
            return alGuardar(ruta)
        }
        override fun cuantasFotos(id: Long): Int? = fotos.size
        override fun subirFoto(id: Long, foto: File): Respuesta {
            pasos += "foto"
            val texto = foto.readText()
            return alSubirFoto(texto).also { if (it is Respuesta.Bien) fotos += texto }
        }
        override fun publicar(id: Long, ensenarInclinacion: Boolean): Respuesta {
            pasos += "publicar"
            publicadas += id to ensenarInclinacion
            return alPublicar().also { if (it is Respuesta.Bien) publicada = true }
        }
        /** La clave y el id, si se sabe, de lo que se manda eliminar. */
        val eliminadas = mutableListOf<Pair<String, Long?>>()
        var alEliminar: () -> Respuesta = { Respuesta.Bien() }
        override fun eliminar(clave: String, id: Long?): Respuesta {
            pasos += "eliminar"
            eliminadas += clave to id
            return alEliminar()
        }
        /** Cómo queda en el servidor. */
        var publicada = false
        var alRetirar: () -> Respuesta = { Respuesta.Bien() }
        override fun dejarDePublicar(id: Long): Respuesta {
            pasos += "retirar"
            return alRetirar().also { if (it is Respuesta.Bien) publicada = false }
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

    // ---------- Publicar ----------

    @Test
    fun sePublicaUnaVezYDespuesDeSusFotos() {
        conFotos("a", 2, Visibilidad(publicar = true, ensenarInclinacion = true))
        conFotos("b", 0, Visibilidad(publicar = true, ensenarInclinacion = false))
        val servidor = Servidor()
        val subida = SubidaPendientes(almacen, servidor)
        assertFalse(subida.subir("yo@test.com"))
        assertFalse(subida.subir("yo@test.com"))
        assertEquals(listOf("ruta", "foto", "foto", "publicar", "ruta", "publicar"), servidor.pasos)
        assertEquals(listOf(7L to true, 7L to false), servidor.publicadas)
        assertEquals(0, File(carpeta.root, "rutas").listFiles()!!.size)
    }

    @Test
    fun siFaltaUnaFotoTodaviaNoSePublica() {
        conFotos("a", 1, Visibilidad(publicar = true, ensenarInclinacion = true))
        val servidor = Servidor().apply { alSubirFoto = { Respuesta.Reintentar } }
        assertTrue(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertEquals(listOf("ruta", "foto"), servidor.pasos)
        assertTrue(almacen.de("yo@test.com").single().publicar)
    }

    @Test
    fun enSoloYoNoSePublicaNunca() {
        conFotos("a", 1)
        conFotos("b", 1, Visibilidad(publicar = false, ensenarInclinacion = true))
        val servidor = Servidor()
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertEquals(2, servidor.rutas.size)
        assertFalse("publicar" in servidor.pasos)
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun unaFichaDeAntesNoSePublica() {
        almacen.guardar(ruta("a"), "yo@test.com", visibilidad = Visibilidad(publicar = true, ensenarInclinacion = true))
        File(carpeta.root, "rutas/a.json").writeText(
            """{"clave":"a","email":"yo@test.com","nombre":"Ruta a","fecha":"2026-12-27","horaInicio":"10:00:00",""" +
                """"distanciaKm":34.2,"fotosSubidas":0,"rechazada":false}"""
        )
        val servidor = Servidor()
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertEquals(listOf("ruta"), servidor.pasos)
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun siSePierdeLaRespuestaAlPublicarSoloSeRepiteEso() {
        conFotos("a", 1, Visibilidad(publicar = true, ensenarInclinacion = true))
        val servidor = Servidor().apply { alPublicar = { Respuesta.Reintentar } }
        val subida = SubidaPendientes(almacen, servidor)
        assertTrue(subida.subir("yo@test.com"))
        assertEquals(listOf("ruta", "foto", "publicar"), servidor.pasos)

        servidor.alPublicar = { Respuesta.Bien() }
        assertFalse(subida.subir("yo@test.com"))
        assertEquals(listOf("ruta", "foto", "publicar", "publicar"), servidor.pasos)
        assertNull(textoPendientes(almacen.de("yo@test.com")))
    }

    @Test
    fun siElServidorNoDejaPublicarSeAvisaYNoSeReintenta() {
        conFotos("a", 0, Visibilidad(publicar = true, ensenarInclinacion = true))
        val servidor = Servidor().apply { alPublicar = { Respuesta.Rechazada } }
        val subida = SubidaPendientes(almacen, servidor)
        assertFalse(subida.subir("yo@test.com"))
        val queda = almacen.de("yo@test.com").single()
        assertTrue(queda.noPublicada)
        assertFalse(queda.rechazada)
        assertFalse(queda.enMarcha)

        assertFalse(subida.subir("yo@test.com"))
        assertEquals(listOf("ruta", "publicar"), servidor.pasos)
    }

    @Test
    fun conLaSesionCaducadaSePublicaAlVolverAEntrar() {
        conFotos("a", 0, Visibilidad(publicar = true, ensenarInclinacion = true))
        val servidor = Servidor().apply { alPublicar = { Respuesta.SinSesion } }
        val subida = SubidaPendientes(almacen, servidor)
        assertFalse(subida.subir("yo@test.com"))
        assertTrue(almacen.de("yo@test.com").single().enMarcha)

        servidor.alPublicar = { Respuesta.Bien() }
        subida.subir("yo@test.com")
        assertEquals(listOf("ruta", "publicar", "publicar"), servidor.pasos)
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun siSeBorraMientrasSeSubeNoSePublica() {
        val visibilidad = Visibilidad(publicar = true, ensenarInclinacion = true)
        conFotos("a", 0, visibilidad)
        val alGuardar = Servidor().apply { this.alGuardar = { almacen.borrar("a"); Respuesta.Bien(7) } }
        assertFalse(SubidaPendientes(almacen, alGuardar).subir("yo@test.com"))
        assertEquals(listOf("ruta"), alGuardar.pasos)

        conFotos("a", 1, visibilidad)
        val enLaFoto = Servidor().apply { alSubirFoto = { almacen.borrar("a"); Respuesta.Bien() } }
        assertFalse(SubidaPendientes(almacen, enLaFoto).subir("yo@test.com"))
        assertEquals(listOf("ruta", "foto"), enLaFoto.pasos)
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    // ---------- Cambiar de idea mientras se sube ----------

    private val todos = Visibilidad(publicar = true, ensenarInclinacion = true)
    private fun unica() = almacen.de("yo@test.com").single()

    @Test
    fun siPasaASoloYoMientrasSubenLasFotosNoSePublica() {
        conFotos("a", 2, todos)
        val servidor = Servidor()
        servidor.alSubirFoto = { almacen.cambiar("a") { it.copy(publicar = false) }; Respuesta.Bien() }
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertEquals(listOf("ruta", "foto", "foto"), servidor.pasos)
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun siCambiaLaInclinacionMientrasSubeValeLaUltima() {
        conFotos("a", 2, todos)
        val servidor = Servidor()
        servidor.alSubirFoto = { almacen.cambiarSubida(7, null) { it.copy(ensenarInclinacion = false) }; Respuesta.Bien() }
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertEquals(listOf(7L to false), servidor.publicadas)
    }

    @Test
    fun siCambiaLaInclinacionMientrasSePublicaSeVuelveAMandar() {
        conFotos("a", 0, todos)
        val servidor = Servidor()
        servidor.alPublicar = { almacen.cambiarSubida(7, null) { it.con(Visibilidad(true, false)) }; Respuesta.Bien() }
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertEquals(listOf(7L to true, 7L to false), servidor.publicadas)
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun unCambioEnOtraRutaDeLaColaTambienCuenta() {
        conFotos("a", 0, todos)
        conFotos("b", 0, todos)
        almacen.cambiar("b") { it.copy(idServidor = 8) }
        val servidor = Servidor()
        servidor.alPublicar = { almacen.cambiarSubida(8, null) { it.copy(publicar = false) }; Respuesta.Bien() }
        SubidaPendientes(almacen, servidor).subir("yo@test.com")
        assertEquals(listOf(7L to true), servidor.publicadas)
    }

    @Test
    fun siDejaDeQuererPublicarlaMientrasSePublicaSeRetira() {
        conFotos("a", 0, todos)
        val servidor = Servidor()
        servidor.alPublicar = { almacen.noPublicar(unica()); Respuesta.Bien() }
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertEquals(listOf("ruta", "publicar", "retirar"), servidor.pasos)
        assertFalse(servidor.publicada)
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun siConfirmaCuandoYaSeHabiaPublicadoSeRetira() {
        conFotos("a", 0, todos)
        val servidor = Servidor().apply { alPublicar = { Respuesta.Reintentar } }
        val subida = SubidaPendientes(almacen, servidor)
        subida.subir("yo@test.com")
        val enElDialogo = unica()
        servidor.alPublicar = { Respuesta.Bien() }
        subida.subir("yo@test.com")
        assertTrue(servidor.publicada)

        almacen.noPublicar(enElDialogo)
        assertFalse(subida.subir("yo@test.com"))
        assertFalse(servidor.publicada)
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun siSePublicoSinRespuestaYSeDescartaSeRetiraAunqueTarde() {
        conFotos("a", 0, todos)
        val servidor = Servidor()
        servidor.alPublicar = { servidor.publicada = true; Respuesta.Reintentar } // llega, pero se corta al contestar
        val subida = SubidaPendientes(almacen, servidor)
        assertTrue(subida.subir("yo@test.com"))

        almacen.noPublicar(unica())
        assertTrue(almacen.visibles("yo@test.com").isEmpty())
        servidor.alRetirar = { Respuesta.Reintentar }
        assertTrue(subida.subir("yo@test.com"))
        assertTrue(unica().retirar)

        servidor.alRetirar = { Respuesta.Bien() }
        assertFalse(subida.subir("yo@test.com"))
        assertFalse(servidor.publicada)
        assertEquals(1, servidor.publicadas.size)
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun alNoPublicarLasFotosQueFaltanSeSubenIgual() {
        conFotos("a", 2, todos)
        val servidor = Servidor().apply { alSubirFoto = { Respuesta.Reintentar } }
        val subida = SubidaPendientes(almacen, servidor)
        subida.subir("yo@test.com")
        almacen.noPublicar(unica())
        assertEquals(2, almacen.fotos("a").size)

        // Primero se retira; si las fotos no pueden subir, vuelve a verse que faltan
        assertTrue(subida.subir("yo@test.com"))
        assertEquals("Fotos sin subir", textoPendientes(almacen.visibles("yo@test.com"))!!.first)

        servidor.alSubirFoto = { Respuesta.Bien() }
        assertFalse(subida.subir("yo@test.com"))
        assertEquals(listOf("foto 0", "foto 1"), servidor.fotos)
        assertFalse("publicar" in servidor.pasos)
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun siElServidorNoDejaRetirarNoSeOlvidaNiSeInsiste() {
        conFotos("a", 0, todos)
        val servidor = Servidor().apply { alPublicar = { Respuesta.Reintentar }; alRetirar = { Respuesta.Rechazada } }
        val subida = SubidaPendientes(almacen, servidor)
        subida.subir("yo@test.com")
        almacen.noPublicar(unica())
        assertFalse(subida.subir("yo@test.com"))
        assertTrue(unica().retirar)
        assertTrue(unica().enMarcha) // se prueba otra vez al abrir la app
    }

    @Test
    fun siLaRutaYaNoEstaEnElServidorNoQuedaNadaNiAviso() {
        conFotos("a", 0, todos)
        conFotos("b", 0, todos)
        almacen.cambiar("b") { it.copy(idServidor = 8).con(Visibilidad(false, false)) }
        val servidor = Servidor().apply { alPublicar = { Respuesta.NoExiste }; alRetirar = { Respuesta.NoExiste } }
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun publicarlaDesdeEditarQuitaElAviso() {
        conFotos("a", 0, todos)
        val servidor = Servidor().apply { alPublicar = { Respuesta.Rechazada } }
        val subida = SubidaPendientes(almacen, servidor)
        subida.subir("yo@test.com")
        assertTrue(unica().noPublicada)

        almacen.cambiarSubida(7, null) { it.con(todos) }
        servidor.alPublicar = { Respuesta.Bien() }
        subida.subir("yo@test.com")
        assertTrue(almacen.de("yo@test.com").isEmpty())
        assertNull(almacen.cambiarSubida(7, null) { it.con(todos) })
    }

    @Test
    fun siSeHaSubidoConElDialogoAbiertoNoSeBorra() {
        conFotos("a", 1)
        assertTrue(almacen.borrarSinSubir("a"))
        conFotos("b", 1)
        almacen.cambiar("b") { it.copy(idServidor = 7) }
        assertFalse(almacen.borrarSinSubir("b"))
        assertEquals(1, almacen.fotos("b").size)
        assertFalse(almacen.borrarSinSubir("a")) // ya no está
    }

    @Test
    fun borrarUnaQueSeAcabaDeSubirNoLaPublica() {
        conFotos("a", 2, todos)
        val servidor = Servidor()
        servidor.alSubirFoto = { assertFalse(almacen.borrarSinSubir("a")); Respuesta.Reintentar }
        val subida = SubidaPendientes(almacen, servidor)
        assertTrue(subida.subir("yo@test.com"))
        assertTrue(unica().retirar)
        assertEquals(2, almacen.fotos("a").size)

        servidor.alSubirFoto = { Respuesta.Bien() }
        assertFalse(subida.subir("yo@test.com"))
        assertFalse("publicar" in servidor.pasos)
        assertEquals(listOf("foto 0", "foto 1"), servidor.fotos)
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun borrarUnaEnSoloYoQueSeAcabaDeSubirNoTocaLaFicha() {
        conFotos("a", 1)
        val antes = almacen.cambiar("a") { it.copy(idServidor = 7) }
        assertFalse(almacen.borrarSinSubir("a"))
        assertEquals(antes, unica())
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
        val rechazada = una.copy(rechazada = true)
        assertEquals("1 ruta no se ha podido subir", textoPendientes(listOf(rechazada))!!.first)

        val publica = una.copy(publicar = true)
        assertEquals("1 ruta sin subir" to "Se subirá y se publicará sola con internet", textoPendientes(listOf(publica)))
        assertEquals(
            "3 rutas sin subir" to "Se subirán y se publicarán solas con internet",
            textoPendientes(listOf(publica, publica, publica))
        )
        assertEquals("2 rutas sin subir" to "Se subirán solas con internet", textoPendientes(listOf(una, publica)))

        val fotos = una.copy(idServidor = 7)
        val subida = publica.copy(idServidor = 7)
        assertEquals("Fotos sin subir" to "Se subirán solas con internet", textoPendientes(listOf(fotos)))
        assertEquals("1 ruta sin publicar" to "Se publicará sola con internet", textoPendientes(listOf(subida, fotos)))
        assertEquals("2 rutas sin publicar" to "Se publicarán solas con internet", textoPendientes(listOf(subida, subida)))
        assertEquals("1 ruta sin subir" to "Se subirá sola con internet", textoPendientes(listOf(subida, una)))

        val noPublicada = subida.copy(noPublicada = true)
        assertEquals("1 ruta no se ha publicado" to "Toca para verlo", textoPendientes(listOf(noPublicada)))
        assertEquals("2 rutas no se han publicado" to "Toca para verlo", textoPendientes(listOf(noPublicada, noPublicada)))
        assertEquals("1 ruta no se ha podido subir" to "Toca para verlo", textoPendientes(listOf(noPublicada, rechazada)))
        assertEquals("Fotos sin subir", textoPendientes(listOf(noPublicada, rechazada, fotos))!!.first)
    }

    // ---------- Editar, eliminar y salir de la comunidad ----------

    private fun subida(clave: String, id: Long, visibilidad: Visibilidad, email: String = "yo@test.com") =
        almacen.apuntar(ruta(clave), email, id, visibilidad)

    @Test
    fun unaNoPublicadaQueSePublicaAlEditarDejaDeAvisar() {
        subida("a", 7, todos)
        almacen.cambiarSubida(7, null) { it.copy(noPublicada = true) }
        assertEquals("1 ruta no se ha publicado", textoPendientes(almacen.visibles("yo@test.com"))?.first)

        almacen.cambiarSubida(7, null) { it.con(todos) }
        assertFalse(SubidaPendientes(almacen, Servidor()).subir("yo@test.com"))
        assertNull(textoPendientes(almacen.visibles("yo@test.com")))
    }

    @Test
    fun siAlEditarPasaASoloYoLaColaLaRetira() {
        subida("a", 7, todos)
        almacen.cambiarSubida(7, null) { it.con(Visibilidad(false, true)) }
        val servidor = Servidor().apply { publicada = true }
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertFalse("publicar" in servidor.pasos)
        assertFalse(servidor.publicada)
    }

    @Test
    fun alEliminarLaRutaSuFichaNoVuelve() {
        subida("a", 7, todos)
        subida("b", 8, todos)
        almacen.cambiarSubida(7, null) { it.copy(noPublicada = true) }
        almacen.borrarSubida(7, null)
        almacen.borrarSubida(99, null)
        assertNull(almacen.subida(7, null))
        assertEquals("b", almacen.subida(8, null)?.clave)
        assertEquals("b", almacen.de("yo@test.com").single().clave)
    }

    @Test
    fun alSalirDeLaComunidadLoQueEsperabaYaNoSePublica() {
        conFotos("a", 1, todos) // sin subir
        subida("b", 8, todos)
        subida("c", 9, todos)
        almacen.cambiarSubida(9, null) { it.copy(noPublicada = true) }
        subida("d", 10, todos, email = "otra@test.com")

        almacen.noPublicarNinguna("Yo@test.com")

        val servidor = Servidor()
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertFalse("publicar" in servidor.pasos)
        assertEquals(1, servidor.rutas.size) // la ruta y sus fotos se suben igual
        assertEquals(1, servidor.fotos.size)
        assertTrue(almacen.de("yo@test.com").isEmpty())
        assertTrue(almacen.de("otra@test.com").single().publicar)
    }

    // ---------- Ya está en el servidor, pero la ficha no lo sabe (se perdió la respuesta) ----------

    private val soloYo = Visibilidad(publicar = false, ensenarInclinacion = true)

    @Test
    fun alEditarSeEncuentraPorLaClaveYSeApuntaElId() {
        conFotos("a", 0, todos)
        assertNull(almacen.subida(7, null)) // un servidor antiguo no manda la clave: como antes
        assertNull(almacen.subida(7, "otra"))
        assertTrue(almacen.subida(7, "a")!!.publicar)

        val queda = almacen.cambiarSubida(7, "a") { it.con(soloYo) }!!
        assertEquals(7L, queda.idServidor)
        assertTrue(queda.retirar)

        val servidor = Servidor()
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertEquals(listOf("retirar"), servidor.pasos)
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun siPasaASoloYoConLaSubidaEnVueloNoSePublica() {
        conFotos("a", 0, todos)
        val servidor = Servidor()
        servidor.alGuardar = { almacen.cambiarSubida(7, "a") { it.con(soloYo) }; Respuesta.Bien(7) }
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertFalse("publicar" in servidor.pasos)
    }

    @Test
    fun alEliminarUnaSinIdNoSeVuelveACrear() {
        conFotos("a", 2, todos)
        assertTrue(almacen.borrarSubida(7, "a"))
        assertTrue(almacen.visibles("yo@test.com").isEmpty())
        assertNull(almacen.subida(7, "a"))
        assertTrue(almacen.fotos("a").isEmpty())

        // Por si una subida cortada llegó tarde, se mira en el servidor y se elimina
        val servidor = Servidor().apply { alEliminar = { Respuesta.Reintentar } }
        val subida = SubidaPendientes(almacen, servidor)
        assertTrue(subida.subir("yo@test.com"))
        assertEquals(listOf("eliminar"), servidor.pasos)

        servidor.alEliminar = { Respuesta.Bien() }
        assertFalse(subida.subir("yo@test.com"))
        assertEquals("a" to null, servidor.eliminadas.last())
        assertFalse("ruta" in servidor.pasos)
        assertEquals(0, File(carpeta.root, "rutas").listFiles()!!.size)
    }

    @Test
    fun siSeEliminaConLaSubidaEnVueloSeBorraLaQueSeAcabaDeCrear() {
        conFotos("a", 1, todos)
        val servidor = Servidor()
        servidor.alGuardar = { almacen.borrarSubida(7, "a"); Respuesta.Bien(9) }
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertEquals(listOf("ruta", "eliminar"), servidor.pasos)
        assertEquals("a" to 9L, servidor.eliminadas.single())
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun siSeEliminaYLaSubidaSePierdeSeMiraEnLaSiguienteVuelta() {
        conFotos("a", 0, todos)
        val servidor = Servidor()
        servidor.alGuardar = { almacen.borrarSubida(7, "a"); Respuesta.Reintentar }
        val subida = SubidaPendientes(almacen, servidor)
        subida.subir("yo@test.com")
        assertFalse(subida.subir("yo@test.com"))
        assertEquals("eliminar", servidor.pasos.last())
        assertEquals(1, servidor.rutas.size)
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun siAlEliminarYaSeHabiaCreadoOtraTambienSeBorra() {
        subida("a", 9, todos) // la cola la recreó con otro id mientras se eliminaba la 7
        assertTrue(almacen.borrarSubida(7, "a"))
        val servidor = Servidor()
        SubidaPendientes(almacen, servidor).subir("yo@test.com")
        assertEquals("a" to 9L, servidor.eliminadas.single())
        assertEquals(listOf("eliminar"), servidor.pasos)
    }

    /** Lo que hace el detalle: apunta el id antes de pedir que se elimine. */
    private fun apuntarId() = almacen.cambiarSubida(7, "a") { it }

    @Test
    fun siSePierdeLaRespuestaAlEliminarNoSeVuelveACrear() {
        conFotos("a", 1, todos)
        apuntarId()
        val servidor = Servidor().apply { alSubirFoto = { Respuesta.Rechazada }; alPublicar = { Respuesta.NoExiste } }
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertFalse("ruta" in servidor.pasos)
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun siSePierdeLaRespuestaAlEliminarConLaSubidaEnVueloLaNuevaSobra() {
        conFotos("a", 0, todos)
        val servidor = Servidor().apply { alGuardar = { apuntarId(); Respuesta.Bien(9) } }
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertEquals(listOf("ruta", "eliminar"), servidor.pasos)
        assertEquals("a" to 9L, servidor.eliminadas.single())
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun siSeEliminaConLaSubidaEnVueloYElIdApuntadoTambienSeBorraLaNueva() {
        conFotos("a", 0, todos)
        val servidor = Servidor()
        servidor.alGuardar = { apuntarId(); almacen.borrarSubida(7, "a"); Respuesta.Bien(9) }
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertEquals("a" to 9L, servidor.eliminadas.single())
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    @Test
    fun borrarDesdeElAvisoConLaSubidaEnVueloTambienLaElimina() {
        conFotos("a", 0, todos)
        val servidor = Servidor()
        servidor.alGuardar = { assertTrue(almacen.borrarSinSubir("a")); Respuesta.Bien(7) }
        assertFalse(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
        assertEquals(listOf("ruta", "eliminar"), servidor.pasos)
    }

    @Test
    fun unaRechazadaSeBorraSinMas() {
        conFotos("a", 1)
        almacen.cambiar("a") { it.copy(rechazada = true) }
        assertTrue(almacen.borrarSinSubir("a"))
        assertTrue(almacen.de("yo@test.com").isEmpty())
    }

    // ---------- Mientras la lleva una pantalla, la cola no la toca ----------

    @Test
    fun laColaNoTocaLaQueLlevaUnaPantalla() {
        repeat(2) { almacen.guardarFoto("p", it, "foto $it".toByteArray()) }
        subida("p", 7, todos)
        almacen.apartar("p")
        val servidor = Servidor()
        val cola = SubidaPendientes(almacen, servidor)
        try {
            assertFalse(cola.subir("yo@test.com"))
            assertTrue(servidor.pasos.isEmpty())
            assertTrue(almacen.visibles("yo@test.com").isEmpty())

            // La pantalla sube la primera y se cierra: la cola sigue por la segunda
            servidor.fotos += "foto 0"
            almacen.fotoSubida("p", almacen.fotos("p").first())
        } finally {
            almacen.soltar("p")
        }
        assertFalse(cola.subir("yo@test.com"))
        assertEquals(listOf("foto 0", "foto 1"), servidor.fotos)
        assertEquals(listOf("foto", "publicar"), servidor.pasos)
    }

    @Test
    fun siSeApartaConLaSubidaEnVueloLaColaPara() {
        conFotos("p", 1, todos)
        val servidor = Servidor()
        servidor.alGuardar = { almacen.apartar("p"); Respuesta.Bien(7) }
        try {
            assertTrue(SubidaPendientes(almacen, servidor).subir("yo@test.com"))
            assertEquals(listOf("ruta"), servidor.pasos)
            assertEquals(7L, almacen.pendiente("p")!!.idServidor)
        } finally {
            almacen.soltar("p")
        }
    }

    @Test
    fun lasFotosDeUnIntentoAnteriorNoSeSuben() {
        almacen.guardarFoto("a", 3, "vieja".toByteArray())
        File(carpeta.root, "rutas/a_4.jpg.tmp").writeText("a medias")
        assertEquals(1, almacen.fotos("a").size)
        almacen.borrarFotos("a")
        assertEquals(0, File(carpeta.root, "rutas").listFiles()!!.size)
    }
}

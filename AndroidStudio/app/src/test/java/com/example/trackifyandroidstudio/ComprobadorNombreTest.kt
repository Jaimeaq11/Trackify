package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Test

class ComprobadorNombreTest {

    private val esperas = mutableListOf<Pair<Long, () -> Unit>>()
    private val peticiones = mutableListOf<Pair<String, (Boolean?) -> Unit>>()
    private val estados = mutableListOf<EstadoNombre>()

    private val comprobador = ComprobadorNombre(
        esperar = { ms, accion -> esperas += ms to accion },
        pedir = { nombre, alContestar -> peticiones += nombre to alContestar },
        alCambiar = { estados += it }
    )

    private fun vencerEsperas() = esperas.toList().also { esperas.clear() }.forEach { it.second() }
    private fun pedidos() = peticiones.map { it.first }

    @Test
    fun preguntaSoloAlDejarDeEscribir() {
        listOf("ana", "ana1", "ana12").forEach { comprobador.escribir(it) }
        assertEquals(emptyList<String>(), pedidos())
        assertEquals(listOf(400L, 400L, 400L), esperas.map { it.first })
        vencerEsperas()
        assertEquals(listOf("ana12"), pedidos())
        assertEquals(EstadoNombre.Comprobando, estados.last())
    }

    @Test
    fun diceSiEstaLibreOCogido() {
        comprobador.escribir("ana")
        vencerEsperas()
        peticiones.last().second(true)
        assertEquals(EstadoNombre.Libre, estados.last())
        comprobador.escribir("jaime")
        assertEquals(EstadoNombre.Comprobando, estados.last())
        vencerEsperas()
        peticiones.last().second(false)
        assertEquals(EstadoNombre.Cogido, estados.last())
    }

    @Test
    fun unaRespuestaViejaNoCuenta() {
        comprobador.escribir("ana")
        vencerEsperas()
        comprobador.escribir("ana2")
        peticiones.single().second(true)
        assertEquals(EstadoNombre.Comprobando, estados.last())
    }

    @Test
    fun unaRespuestaViejaNoCuentaSiSeHaBorrado() {
        comprobador.escribir("ana")
        vencerEsperas()
        comprobador.escribir("")
        peticiones.single().second(true)
        assertEquals(EstadoNombre.Vacio, estados.last())
    }

    @Test
    fun malEscritoNoPregunta() {
        comprobador.escribir("ana")
        comprobador.escribir("an")
        vencerEsperas()
        assertEquals(EstadoNombre.MalEscrito("Al menos 3 caracteres"), estados.last())
        assertEquals(emptyList<String>(), pedidos())
    }

    @Test
    fun conArrobaMayusculasYEspacioValeIgual() {
        comprobador.escribir(" @Jaime ")
        vencerEsperas()
        assertEquals(listOf("jaime"), pedidos())
    }

    @Test
    fun soloLaArrobaEsVacio() {
        comprobador.escribir("@")
        assertEquals(listOf<EstadoNombre>(EstadoNombre.Vacio), estados)
    }

    @Test
    fun elPropioEstaLibreSinPreguntar() {
        comprobador.escribir("Jaime", propio = "jaime")
        vencerEsperas()
        assertEquals(EstadoNombre.Libre, estados.last())
        assertEquals(emptyList<String>(), pedidos())
    }

    @Test
    fun loQueSeDiceBajoElCampo() {
        assertEquals("Comprobando…", EstadoNombre.Comprobando.nota("ana", null))
        assertEquals("Está libre", EstadoNombre.Libre.nota("ana2", "ana"))
        assertEquals(null, EstadoNombre.Libre.nota("ana", "ana"))
        assertEquals("Al menos 3 caracteres", EstadoNombre.MalEscrito("Al menos 3 caracteres").nota("an", null))
        // Los demás errores van en rojo, no aquí
        assertEquals(null, EstadoNombre.MalEscrito("Como mucho 20 caracteres").nota("x".repeat(21), null))
    }

    @Test
    fun borrarElPropioDicePorQueNoSePuedeGuardar() {
        assertEquals("Al menos 3 caracteres", EstadoNombre.Vacio.nota("", "ana"))
        assertEquals(null, EstadoNombre.Vacio.nota("", null))
    }

    @Test
    fun sinConexionSePuedeReintentar() {
        comprobador.escribir("ana")
        vencerEsperas()
        peticiones.last().second(null)
        assertEquals(EstadoNombre.SinComprobar, estados.last())
        comprobador.reintentar()
        assertEquals(EstadoNombre.Comprobando, estados.last())
        assertEquals(listOf("ana", "ana"), pedidos())
        peticiones.last().second(true)
        assertEquals(EstadoNombre.Libre, estados.last())
    }
}

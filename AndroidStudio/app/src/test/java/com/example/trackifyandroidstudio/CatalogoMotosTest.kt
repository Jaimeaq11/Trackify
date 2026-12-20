package com.example.trackifyandroidstudio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CatalogoMotosTest {

    private val catalogo = CatalogoMotos(File("src/main/assets/motos.txt").readText())

    @Test
    fun `solo salen los modelos de la marca escrita`() {
        assertTrue("MT-07" in catalogo.modelos("yamaha"))
        assertTrue("MT-07" !in catalogo.modelos("Honda"))
        assertTrue(catalogo.modelos("Marca inventada").isEmpty())
        assertTrue(catalogo.modelos("").isEmpty())
    }

    @Test
    fun `se busca sin guiones, espacios, tildes ni mayusculas`() {
        assertEquals("MT-07", CatalogoMotos.buscar(catalogo.modelos("Yamaha"), "mt07").first())
        assertTrue("Ténéré 700" in CatalogoMotos.buscar(catalogo.modelos("Yamaha"), "tenere"))
        assertEquals(listOf("Harley-Davidson"), CatalogoMotos.buscar(catalogo.marcas, "harley d"))
    }

    @Test
    fun `primero lo que empieza por lo escrito`() {
        assertEquals(listOf("KTM", "Aktiv"), CatalogoMotos.buscar(listOf("Aktiv", "KTM"), "kt"))
    }

    @Test
    fun `corrige lo que esta en la lista y respeta lo demas`() {
        assertEquals("BMW", CatalogoMotos.corregir(catalogo.marcas, " bmw "))
        assertEquals("Mi invento", CatalogoMotos.corregir(catalogo.marcas, " Mi invento "))
        assertEquals("", CatalogoMotos.corregir(catalogo.marcas, "  "))
    }

    @Test
    fun `la lista no tiene repetidos y cabe en el servidor`() {
        assertEquals(catalogo.marcas.map { it.lowercase() }.distinct().size, catalogo.marcas.size)
        catalogo.marcas.forEach { marca ->
            val modelos = catalogo.modelos(marca)
            assertTrue("$marca sin modelos", modelos.isNotEmpty())
            assertEquals("Repetidos en $marca", modelos.distinct(), modelos)
            assertTrue((modelos + marca).all { it.length <= 40 })
        }
    }
}

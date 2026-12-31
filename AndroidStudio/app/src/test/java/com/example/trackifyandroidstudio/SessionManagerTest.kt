package com.example.trackifyandroidstudio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionManagerTest {

    @Test
    fun otroCorreoEsOtraCuenta() = assertTrue(esOtraCuenta("ana@correo.com", "luis@correo.com"))

    @Test
    fun elMismoCorreoEsLaMismaCuentaAunqueCambienLasMayusculas() {
        assertFalse(esOtraCuenta("ana@correo.com", "ana@correo.com"))
        assertFalse(esOtraCuenta("ana@correo.com", " Ana@Correo.com"))
    }

    @Test
    fun sinCorreoGuardadoNoSeSabeDeQuienEraYSeLimpia() = assertTrue(esOtraCuenta(null, "ana@correo.com"))
}

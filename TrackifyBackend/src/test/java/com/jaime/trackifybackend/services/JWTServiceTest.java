package com.jaime.trackifybackend.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

/** Generación y validación de los tokens JWT de la app móvil (sin arrancar Spring). */
class JWTServiceTest {

    private static final String CLAVE = "clave-de-prueba-solo-para-tests-0123456789abcdef";

    private JWTService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = conClave(CLAVE);
    }

    private static JWTService conClave(String clave) {
        JWTService servicio = new JWTService();
        ReflectionTestUtils.setField(servicio, "claveSecreta", clave);
        return servicio;
    }

    @Test
    void elTokenLlevaElEmailDelUsuario() {
        String token = jwtService.generarToken("piloto@test.com");

        assertThat(jwtService.esTokenValido(token)).isTrue();
        assertThat(jwtService.extraerEmail(token)).isEqualTo("piloto@test.com");
    }

    @Test
    void unTokenManipuladoNoEsValido() {
        String token = jwtService.generarToken("piloto@test.com");
        // Se cambia un carácter de la firma (última parte del token)
        char ultimo = token.charAt(token.length() - 1);
        String manipulado = token.substring(0, token.length() - 1) + (ultimo == 'A' ? 'B' : 'A');

        assertThat(jwtService.esTokenValido(manipulado)).isFalse();
    }

    @Test
    void unTokenFirmadoConOtraClaveNoEsValido() {
        String ajeno = conClave("otra-clave-distinta-de-la-del-servidor-987654321").generarToken("piloto@test.com");

        assertThat(jwtService.esTokenValido(ajeno)).isFalse();
    }

    @Test
    void textoQueNoEsUnTokenNoEsValido() {
        assertThat(jwtService.esTokenValido("hola")).isFalse();
        assertThat(jwtService.esTokenValido("")).isFalse();
    }
}

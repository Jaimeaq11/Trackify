package com.jaime.trackifybackend.controllers;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.emptyOrNullString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Registro y login de la app móvil (/api/auth). */
class AuthRestControllerTest extends ApiTestBase {

    @Test
    void registroCorrectoDevuelveTokenYEntraSinOnboarding() throws Exception {
        String email = emailAleatorio();
        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "  Jaime  ", "email": "%s", "contrasenia": "secreta123"}
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", not(emptyOrNullString())))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.nombre").value("Jaime"))
                .andExpect(jsonPath("$.onboardingCompletado").value(false));
    }

    @Test
    void registroConEmailRepetidoDa400() throws Exception {
        String email = emailAleatorio();
        registrar(email, "secreta123");

        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Otro", "email": "%s", "contrasenia": "otra12345"}
                                """.formatted(email)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registroConContraseniaCortaDa400() throws Exception {
        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Piloto", "email": "%s", "contrasenia": "123"}
                                """.formatted(emailAleatorio())))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registroSinEmailDa400() throws Exception {
        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Piloto", "email": "  ", "contrasenia": "secreta123"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void loginConCredencialesCorrectasDevuelveToken() throws Exception {
        String email = emailAleatorio();
        registrar(email, "secreta123");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "contrasenia": "secreta123"}
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", not(emptyOrNullString())))
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void loginConContraseniaIncorrectaDa401() throws Exception {
        String email = emailAleatorio();
        registrar(email, "secreta123");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "contrasenia": "mala"}
                                """.formatted(email)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginDeUsuarioInexistenteDa401() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "contrasenia": "secreta123"}
                                """.formatted(emailAleatorio())))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginConGoogleSinTokenDa400() throws Exception {
        mockMvc.perform(post("/api/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idToken\": \"\"}"))
                .andExpect(status().isBadRequest());
    }
}

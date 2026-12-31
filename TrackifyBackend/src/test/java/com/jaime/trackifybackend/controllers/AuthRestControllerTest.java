package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.models.Usuario;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.hamcrest.Matchers.startsWith;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Registro y login de la app móvil (/api/auth). */
class AuthRestControllerTest extends ApiTestBase {

    @Test
    void registroCorrectoNoDaTokenHastaVerificarElCorreo() throws Exception {
        String email = emailAleatorio();
        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "  Jaime  ", "email": "%s", "contrasenia": "secreta123"}
                                """.formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.verificacionPendiente").value(true));

        Usuario creado = usuarioRepository.findByEmail(email).orElseThrow();
        assertThat(creado.isVerificado()).isFalse();
        assertThat(creado.getNombre()).isEqualTo("Jaime");
    }

    @Test
    void loginSinVerificarElCorreoDa403ConAviso() throws Exception {
        String email = emailAleatorio();
        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Piloto", "email": "%s", "contrasenia": "secreta123"}
                                """.formatted(email)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "contrasenia": "secreta123"}
                                """.formatted(email)))
                .andExpect(status().isForbidden())
                .andExpect(content().string(startsWith("Verifica")));
    }

    @Test
    void conLaCuentaBloqueadaDiceAdondeEscribir() throws Exception {
        String email = emailAleatorio();
        registrar(email, "secreta123");
        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
        usuario.setBloqueado(true);
        usuarioRepository.save(usuario);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "contrasenia": "secreta123"}
                                """.formatted(email)))
                .andExpect(status().isForbidden())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("escríbenos a contacto@test.com")));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/login").param("bloqueada", ""))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("mailto:contacto@test.com")));
    }

    @Test
    void registrarseEncimaDeUnaCuentaSinVerificarLaSustituye() throws Exception {
        String email = emailAleatorio();
        for (String contrasenia : new String[]{"delintruso1", "delduenio1"}) {
            mockMvc.perform(post("/api/auth/registro")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"nombre": "Piloto", "email": "%s", "contrasenia": "%s"}
                                    """.formatted(email, contrasenia)))
                    .andExpect(status().isCreated());
        }
        assertThat(usuarioRepository.findAll().stream().filter(u -> u.getEmail().equals(email)).count()).isEqualTo(1);
    }

    @Test
    void reenviarVerificacionRespondeIgualExistaONoElCorreo() throws Exception {
        mockMvc.perform(post("/api/auth/reenviar-verificacion")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\"}".formatted(emailAleatorio())))
                .andExpect(status().isOk());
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

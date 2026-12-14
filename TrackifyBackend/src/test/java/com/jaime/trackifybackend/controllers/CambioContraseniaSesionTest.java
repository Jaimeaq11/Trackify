package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Cambiar la contraseña cierra las sesiones abiertas: el JWT del móvil y la sesión web. */
class CambioContraseniaSesionTest extends ApiTestBase {

    @Autowired
    private DetallesUsuarioService usuarioService;

    @Test
    void elTokenDelMovilDejaDeValerAlCambiarLaContrasenia() throws Exception {
        String email = emailAleatorio();
        String token = registrar(email, "secreta1");

        mockMvc.perform(get("/api/rutas").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
        usuarioService.cambiarContrasenia(usuario, "nueva123");

        mockMvc.perform(get("/api/rutas").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());

        // Con la contraseña nueva se entra y el token nuevo sí vale
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "contrasenia": "nueva123"}
                                """.formatted(email)))
                .andExpect(status().isOk());
    }

    @Test
    void laSesionWebSeCierraAlCambiarLaContrasenia() throws Exception {
        String email = emailAleatorio();
        registrar(email, "secreta1");
        MockHttpSession sesion = new MockHttpSession();

        String antes = mockMvc.perform(get("/perfil").with(user(email)).session(sesion))
                .andReturn().getResponse().getRedirectedUrl();
        assertThat(antes).isNotEqualTo("/login?contraseniaCambiada");

        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
        usuarioService.cambiarContrasenia(usuario, "nueva123");

        mockMvc.perform(get("/perfil").with(user(email)).session(sesion))
                .andExpect(redirectedUrl("/login?contraseniaCambiada"));
    }
}

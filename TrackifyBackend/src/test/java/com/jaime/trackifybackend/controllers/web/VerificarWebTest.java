package com.jaime.trackifybackend.controllers.web;

import com.jaime.trackifybackend.repositories.UsuarioRepository;
import com.jaime.trackifybackend.services.CorreoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** Registro web: no se entra hasta verificar el correo. */
@SpringBootTest
@AutoConfigureMockMvc
class VerificarWebTest {

    @MockitoBean
    private CorreoService correoService;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Test
    void registrarseEnLaWebNoIniciaSesionYPideVerificar() throws Exception {
        String email = "web-" + UUID.randomUUID() + "@test.com";
        mockMvc.perform(post("/registro").with(csrf())
                        .param("nombre", "Piloto")
                        .param("email", email)
                        .param("contrasenia", "secreta123")
                        .param("confirmarContrasenia", "secreta123"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/verificar"))
                .andExpect(unauthenticated());
        assertThat(usuarioRepository.findByEmail(email).orElseThrow().isVerificado()).isFalse();

        // Intentar entrar sin verificar lleva al aviso propio
        mockMvc.perform(post("/login").with(csrf())
                        .param("email", email)
                        .param("contrasenia", "secreta123"))
                .andExpect(redirectedUrl("/login?sinVerificar"));
    }

    @Test
    void unEnlaceQueNoValeEnseniaLaPaginaParaReenviar() throws Exception {
        mockMvc.perform(get("/verificar").param("token", "inventado"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/verificar"));
    }

    @Test
    void reenviarEsPublico() throws Exception {
        mockMvc.perform(get("/reenviar-verificacion")).andExpect(status().isOk());
        mockMvc.perform(post("/reenviar-verificacion").with(csrf()).param("email", "nadie@test.com"))
                .andExpect(status().isOk())
                .andExpect(view().name("auth/verificar"));
    }
}

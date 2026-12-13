package com.jaime.trackifybackend.controllers.web;

import com.jaime.trackifybackend.repositories.UsuarioRepository;
import com.jaime.trackifybackend.services.CorreoService;
import com.jaime.trackifybackend.services.VerificacionService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** Verificar el correo: no se entra sin verificar, y el enlace deja dentro (web o app). */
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

    @Autowired
    private VerificacionService verificacionService;

    /** Registra una cuenta y devuelve el token del enlace que se le mandaría por correo. */
    private String registrarYSacarToken(String email) {
        verificacionService.registrar("Piloto", email, "secreta123");
        ArgumentCaptor<String> enlace = ArgumentCaptor.forClass(String.class);
        verify(correoService).enviarVerificacion(eq(email), any(), enlace.capture());
        return enlace.getValue().substring(enlace.getValue().indexOf("token=") + 6);
    }

    @Test
    void elEnlaceEnLaWebVerificaYDejaDentroSinPedirContrasenia() throws Exception {
        String email = "web-" + UUID.randomUUID() + "@test.com";
        String token = registrarYSacarToken(email);

        mockMvc.perform(get("/verificar").param("token", token))
                .andExpect(redirectedUrl("/bienvenida"))
                .andExpect(authenticated().withUsername(email));
        assertThat(usuarioRepository.findByEmail(email).orElseThrow().isVerificado()).isTrue();

        // El enlace solo vale una vez
        mockMvc.perform(get("/verificar").param("token", token))
                .andExpect(view().name("auth/verificar"))
                .andExpect(unauthenticated());
    }

    @Test
    void laAppVerificaConElTokenYRecibeLaSesion() throws Exception {
        String email = "app-" + UUID.randomUUID() + "@test.com";
        String token = registrarYSacarToken(email);

        mockMvc.perform(post("/api/auth/verificar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\": \"%s\"}".formatted(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", not(emptyOrNullString())))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.onboardingCompletado").value(false));

        mockMvc.perform(post("/api/auth/verificar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\": \"%s\"}".formatted(token)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void assetLinksDiceAAndroidQueLaAppEsDeEstaWeb() throws Exception {
        mockMvc.perform(get("/.well-known/assetlinks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].relation[0]").value("delegate_permission/common.handle_all_urls"))
                .andExpect(jsonPath("$[0].target.package_name").value("com.jaimeaq.trackify"))
                .andExpect(jsonPath("$[0].target.sha256_cert_fingerprints[0]").value("AA:BB:CC"))
                .andExpect(jsonPath("$[0].target.sha256_cert_fingerprints[1]").value("DD:EE:FF"));
    }
}

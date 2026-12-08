package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.RutaRepository;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Perfil y eliminación de cuenta desde la app móvil (/api/usuario). */
class UserRestControllerTest extends ApiTestBase {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private RutaRepository rutaRepository;

    @Test
    void actualizarPerfilGuardaDatosYCompletaOnboarding() throws Exception {
        String email = emailAleatorio();
        String token = registrar(email, "secreta123");

        mockMvc.perform(put("/api/usuario/perfil")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre": "Jaime", "pais": "España", "biografia": "Curvas", "fotoURL": ""}
                                """))
                .andExpect(status().isOk());

        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
        assertThat(usuario.getNombre()).isEqualTo("Jaime");
        assertThat(usuario.getPais()).isEqualTo("España");
        assertThat(usuario.getBiografia()).isEqualTo("Curvas");
        assertThat(usuario.isOnboardingCompletado()).isTrue();
    }

    @Test
    void actualizarPerfilSinTokenDa401() throws Exception {
        mockMvc.perform(put("/api/usuario/perfil")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Nadie\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void eliminarCuentaBorraUsuarioYRutasYElTokenDejaDeValer() throws Exception {
        String email = emailAleatorio();
        String token = registrar(email, "secreta123");
        long idRuta = guardarRuta(token, "Se va con la cuenta");

        mockMvc.perform(delete("/api/usuario").header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());

        assertThat(usuarioRepository.findByEmail(email)).isEmpty();
        assertThat(rutaRepository.findById(idRuta)).isEmpty();

        // El token sigue bien firmado, pero su usuario ya no existe: 401 (la app vuelve al login)
        mockMvc.perform(get("/api/rutas").header("Authorization", bearer(token)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void eliminarCuentaNoTocaLasRutasDeOtros() throws Exception {
        String tokenOtro = registrarNuevo();
        long idRutaOtro = guardarRuta(tokenOtro, "De otro piloto");

        String token = registrarNuevo();
        mockMvc.perform(delete("/api/usuario").header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());

        assertThat(rutaRepository.findById(idRutaOtro)).isPresent();
    }
}

package com.jaime.trackifybackend.controllers.web;

import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Panel de administración: acceso solo para admins y sus protecciones. */
@SpringBootTest
@AutoConfigureMockMvc
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DetallesUsuarioService usuarioService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    private Usuario crear(String rol) {
        Usuario u = new Usuario();
        u.setEmail(rol + "-" + UUID.randomUUID() + "@test.com");
        u.setNombre(rol);
        u.setContrasenia("secreta123");
        u.setRol(rol);
        u.setOnboardingCompletado(true);
        usuarioService.guardarUsuario(u);
        return usuarioRepository.findByEmail(u.getEmail()).orElseThrow();
    }

    @Test
    void unPilotoNoEntraEnElPanel() throws Exception {
        Usuario piloto = crear("usuario");
        mockMvc.perform(get("/admin").with(user(piloto.getEmail()).roles("USUARIO")))
                .andExpect(status().isForbidden());
    }

    @Test
    void unAdminVeTodasLasSecciones() throws Exception {
        Usuario admin = crear("admin");
        for (String ruta : new String[]{"/admin", "/admin/usuarios", "/admin/rutas", "/admin/dispositivos",
                "/admin/usuarios/" + admin.getId()}) {
            mockMvc.perform(get(ruta).with(user(admin.getEmail()).roles("ADMIN")))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void unAdminNoPuedeQuitarseElRolNiBloquearse() throws Exception {
        Usuario admin = crear("admin");
        mockMvc.perform(post("/admin/usuarios/" + admin.getId() + "/rol").param("admin", "false")
                        .with(user(admin.getEmail()).roles("ADMIN")).with(csrf()))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post("/admin/usuarios/" + admin.getId() + "/bloqueo").param("bloquear", "true")
                        .with(user(admin.getEmail()).roles("ADMIN")).with(csrf()))
                .andExpect(status().is3xxRedirection());

        Usuario despues = usuarioRepository.findById(admin.getId()).orElseThrow();
        assertThat(despues.esAdmin()).isTrue();
        assertThat(despues.isBloqueado()).isFalse();
    }

    @Test
    void ascenderYBloquearAOtroUsuario() throws Exception {
        Usuario admin = crear("admin");
        Usuario piloto = crear("usuario");

        mockMvc.perform(post("/admin/usuarios/" + piloto.getId() + "/rol").param("admin", "true")
                        .with(user(admin.getEmail()).roles("ADMIN")).with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(usuarioRepository.findById(piloto.getId()).orElseThrow().esAdmin()).isTrue();

        mockMvc.perform(post("/admin/usuarios/" + piloto.getId() + "/bloqueo").param("bloquear", "true")
                        .with(user(admin.getEmail()).roles("ADMIN")).with(csrf()))
                .andExpect(status().is3xxRedirection());

        // Bloqueado: la API no le deja entrar
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"contrasenia\": \"secreta123\"}".formatted(piloto.getEmail())))
                .andExpect(status().isForbidden());
    }

    @Test
    void eliminarUsuarioDesdeElPanel() throws Exception {
        Usuario admin = crear("admin");
        Usuario piloto = crear("usuario");
        mockMvc.perform(post("/admin/usuarios/" + piloto.getId() + "/eliminar").param("confirmacion", "ELIMINAR")
                        .with(user(admin.getEmail()).roles("ADMIN")).with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(usuarioRepository.findById(piloto.getId())).isEmpty();
    }
}

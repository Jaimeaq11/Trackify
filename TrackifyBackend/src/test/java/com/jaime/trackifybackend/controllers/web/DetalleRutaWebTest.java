package com.jaime.trackifybackend.controllers.web;

import com.jaime.trackifybackend.models.Origen;
import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.RutaRepository;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Detalle de ruta en la web (piloto y admin): tiempo en marcha y, si hubo paradas, el total. */
@SpringBootTest
@AutoConfigureMockMvc
class DetalleRutaWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private DetallesUsuarioService usuarioService;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private RutaRepository rutaRepository;

    @Test
    void elTotalSaleSoloSiHuboParadas() throws Exception {
        Usuario admin = new Usuario();
        admin.setEmail("detalle-" + UUID.randomUUID() + "@test.com");
        admin.setNombre("Admin");
        admin.setContrasenia("secreta123");
        admin.setRol("admin");
        admin.setOnboardingCompletado(true);
        usuarioService.guardarUsuario(admin);
        admin = usuarioRepository.findByEmail(admin.getEmail()).orElseThrow();

        long conParadas = ruta(admin, 11400L), antigua = ruta(admin, null);
        for (String base : new String[]{"/rutas/", "/admin/rutas/"}) {
            assertThat(pagina(admin, base + conParadas)).contains("1:00:00").contains("Total 3 h 10 min");
            assertThat(pagina(admin, base + antigua)).contains("1:00:00").doesNotContain("Total ");
        }
    }

    private String pagina(Usuario u, String url) throws Exception {
        return mockMvc.perform(get(url).with(user(u.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private long ruta(Usuario u, Long total) {
        Ruta r = new Ruta();
        r.setNombre("Salida");
        r.setOrigen(Origen.MOVIL);
        r.setUsuario(u);
        r.setDuracionSegundos(3600);
        r.setDuracionTotalSegundos(total);
        return rutaRepository.save(r).getId();
    }
}

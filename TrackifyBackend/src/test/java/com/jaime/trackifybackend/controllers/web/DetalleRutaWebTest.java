package com.jaime.trackifybackend.controllers.web;

import com.jaime.trackifybackend.models.FotoRuta;
import com.jaime.trackifybackend.models.Lado;
import com.jaime.trackifybackend.models.Moto;
import com.jaime.trackifybackend.models.Origen;
import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.FotoRutaRepository;
import com.jaime.trackifybackend.repositories.MotoRepository;
import com.jaime.trackifybackend.repositories.RutaRepository;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Rutas en la web: detalle con el total si hubo paradas, miniaturas del listado y récords por lado. */
@SpringBootTest
@AutoConfigureMockMvc
class DetalleRutaWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private DetallesUsuarioService usuarioService;
    @Autowired private UsuarioRepository usuarioRepository;
    @Autowired private MotoRepository motoRepository;
    @Autowired private RutaRepository rutaRepository;
    @Autowired private FotoRutaRepository fotoRutaRepository;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void elTotalSaleSoloSiHuboParadas() throws Exception {
        Usuario admin = admin();
        long conParadas = ruta(admin, 11400L), antigua = ruta(admin, null);
        assertThat(pagina(admin, "/admin/rutas/" + conParadas)).contains("1:00:00").contains("Total 3 h 10 min");
        assertThat(pagina(admin, "/admin/rutas/" + antigua)).contains("1:00:00").doesNotContain("Total ");
        assertThat(textos(admin, "/rutas/" + conParadas)).contains("En marcha 1 h 00 Total 3 h 10").doesNotContain("Parado");
        assertThat(textos(admin, "/rutas/" + antigua)).contains("En marcha 1 h 00").doesNotContain("Total ");
        // en el Panel, la suma de las dos: 2 h en marcha y 2 h 10 de paradas
        assertThat(textos(admin, "/panel")).contains("En marcha 2 h 00 Total 4 h 10").doesNotContain("Parado");
    }

    @Test
    void elListadoEnseniaUnaMiniaturaYCuantasMasHay() throws Exception {
        Usuario admin = admin();
        Ruta ruta = rutaRepository.findById(ruta(admin, null)).orElseThrow();
        for (int i = 1; i <= 5; i++) {
            FotoRuta f = new FotoRuta();
            f.setRuta(ruta);
            f.setUrl("grande" + i + ".jpg");
            f.setMiniUrl(i == 1 ? null : "mini" + i + ".jpg"); // la 1 es de antes de las miniaturas
            fotoRutaRepository.save(f);
        }

        for (String url : new String[]{"/rutas", "/panel"}) {
            assertThat(pagina(admin, url))
                    .contains("grande1.jpg", "+4", "data-origen=\"MOVIL\"")
                    .doesNotContain("mini2.jpg", "mini3.jpg");
        }
    }

    @Test
    void laMotoSaleEnElListadoSoloSiHayRutasDeVarias() throws Exception {
        Usuario admin = admin();
        Ruta una = rutaRepository.findById(ruta(admin, null)).orElseThrow();
        una.setMoto(moto(admin, "La Negra"));
        rutaRepository.save(una);
        assertThat(textos(admin, "/panel")).doesNotContain("La Negra");

        Ruta otra = rutaRepository.findById(ruta(admin, null)).orElseThrow();
        otra.setMoto(moto(admin, "La Roja"));
        rutaRepository.save(otra);
        assertThat(textos(admin, "/panel")).contains("La Negra", "La Roja");
        assertThat(pagina(admin, "/rutas")).contains("Grabada con el móvil");
        assertThat(textos(admin, "/motos")).contains("La Negra Honda CB500F").doesNotContain("Sin dispositivo");
    }

    private Moto moto(Usuario usuario, String apodo) {
        Moto m = new Moto();
        m.setMarca("Honda");
        m.setModelo("CB500F");
        m.setApodo(apodo);
        m.setUsuario(usuario);
        return motoRepository.save(m);
    }

    @Test
    void cadaLadoTieneSuRecordConSuRuta() throws Exception {
        Usuario admin = admin();
        Ruta ruta = rutaRepository.findById(ruta(admin, null)).orElseThrow();
        ruta.setInclinacionMaxIzquierda(41.5);
        rutaRepository.save(ruta);

        // la izquierda, con su moto inclinada y su ruta; la derecha no se midió
        assertThat(pagina(admin, "/panel")).contains("rotate(-41.5)", "sin-medir", "/rutas/" + ruta.getId());
        assertThat(textos(admin, "/panel")).contains("Inclinación máxima 41,5° Izquierda Salida — Derecha");
        assertThat(textos(admin, "/rutas/" + ruta.getId())).contains("Inclinación máxima 41,5° Izquierda — Derecha");
        // las estadísticas viven en el Panel (el perfil ya no las repite)
        assertThat(textos(admin, "/perfil")).doesNotContain("Inclinación máxima");
    }

    @Test
    void laTrazadaLlevaElLadoDeCadaPunto() throws Exception {
        Usuario admin = admin();
        long id = ruta(admin, null);
        punto(id, 30, Lado.IZQUIERDA);
        punto(id, 20, Lado.DERECHA);
        punto(id, 0, null);

        mockMvc.perform(get("/rutas/" + id + "/trazada").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0][3]").value(30.0))
                .andExpect(jsonPath("$[0][5]").value("IZQUIERDA"))
                .andExpect(jsonPath("$[1][5]").value("DERECHA"))
                .andExpect(jsonPath("$[2][5]").value(nullValue()));
    }

    @Test
    void losMapasSeCortanDondeNoHuboGps() throws Exception {
        Usuario admin = admin();
        long id = ruta(admin, null);
        punto(id, 37.2, -6.9);
        punto(id, 37.2001, -6.9);
        punto(id, 0, 0);
        punto(id, 37.201, -6.9);

        mockMvc.perform(get("/rutas/" + id + "/trazada").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0][6]").value(false))
                .andExpect(jsonPath("$[1][6]").value(false))
                .andExpect(jsonPath("$[2][6]").value(true));
        mockMvc.perform(get("/mapa/trazadas").with(user(admin.getEmail()).roles("ADMIN")))
                .andExpect(jsonPath("$[0].tramos.length()").value(2))
                .andExpect(jsonPath("$[0].tramos[0].length()").value(2))
                .andExpect(jsonPath("$[0].tramos[1].length()").value(1));
    }

    private void punto(long rutaId, double latitud, double longitud) {
        jdbc.update("insert into datos (ruta_id, latitud, longitud, velocidad, inclinacion) values (?, ?, ?, 60, 10)",
                rutaId, latitud, longitud);
    }

    private void punto(long rutaId, double inclinacion, Lado lado) {
        jdbc.update("insert into datos (ruta_id, latitud, longitud, velocidad, inclinacion, lado) values (?, 37.2, -6.9, 60, ?, ?)",
                rutaId, inclinacion, lado == null ? null : lado.name());
    }

    private Usuario admin() {
        Usuario admin = new Usuario();
        admin.setEmail("detalle-" + UUID.randomUUID() + "@test.com");
        admin.setNombre("Admin");
        admin.setContrasenia("secreta123");
        admin.setRol("admin");
        admin.setOnboardingCompletado(true);
        usuarioService.guardarUsuario(admin);
        return usuarioRepository.findByEmail(admin.getEmail()).orElseThrow();
    }

    private String pagina(Usuario u, String url) throws Exception {
        return mockMvc.perform(get(url).with(user(u.getEmail()).roles("ADMIN")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    /** Lo que se lee en la página, sin etiquetas. */
    private String textos(Usuario u, String url) throws Exception {
        return pagina(u, url).replaceAll("(?s)<!--.*?-->|<[^>]*>", " ").replaceAll("\\s+", " ");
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

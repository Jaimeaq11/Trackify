package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.repositories.RutaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Rutas de la app móvil (/api/rutas): guardar, listar, puntos, editar, borrar y permisos. */
class RutaControllerTest extends ApiTestBase {

    @Autowired
    private RutaRepository rutaRepository;
    @Autowired
    private JdbcTemplate jdbc;

    // ---------- Autenticación ----------

    @Test
    void sinTokenDa401() throws Exception {
        mockMvc.perform(get("/api/rutas"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void conTokenFalsoDa401() throws Exception {
        mockMvc.perform(get("/api/rutas").header("Authorization", bearer("esto.no.es-un-token")))
                .andExpect(status().isUnauthorized());
    }

    // ---------- Flujo normal ----------

    @Test
    void guardarRutaYListarla() throws Exception {
        String token = registrarNuevo();
        long id = guardarRuta(token, "Curvas de Aracena");

        mockMvc.perform(get("/api/rutas").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(id))
                .andExpect(jsonPath("$[0].nombre").value("Curvas de Aracena"))
                .andExpect(jsonPath("$[0].fecha").value("2026-12-08"))
                .andExpect(jsonPath("$[0].distanciaKm").value(25.4))
                .andExpect(jsonPath("$[0].inclinacionMaxima").value(41.5))
                // El listado no manda los puntos (se piden aparte al abrir el detalle)
                .andExpect(jsonPath("$[0].puntos").doesNotExist());
    }

    @Test
    void lasRutasDelMismoDiaSalenPorHoraLaMasRecientePrimero() throws Exception {
        String token = registrarNuevo();
        // Guardadas en otro orden del que se hicieron (p. ej. una subida que se reintentó más tarde)
        for (String hora : new String[]{"16:00:00", "20:00:00", "09:00:00"}) {
            mockMvc.perform(post("/api/rutas")
                            .header("Authorization", bearer(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(rutaJson("Ruta " + hora).replace("\"horaInicio\": \"10:00:00\"", "\"horaInicio\": \"" + hora + "\"")))
                    .andExpect(status().isOk());
        }

        mockMvc.perform(get("/api/rutas").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$[0].nombre").value("Ruta 20:00:00"))
                .andExpect(jsonPath("$[1].nombre").value("Ruta 16:00:00"))
                .andExpect(jsonPath("$[2].nombre").value("Ruta 09:00:00"));
    }

    @Test
    void cadaUsuarioSoloVeSusRutas() throws Exception {
        String tokenA = registrarNuevo();
        String tokenB = registrarNuevo();
        guardarRuta(tokenA, "Ruta de A");

        mockMvc.perform(get("/api/rutas").header("Authorization", bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void puntosDeLaRutaEnElOrdenEnQueSeGrabaron() throws Exception {
        String token = registrarNuevo();
        long id = guardarRuta(token, "Con puntos");

        // La hora llega desde la app como "2026-12-08T10:00:02" y se guarda como hora
        mockMvc.perform(get("/api/rutas/{id}/puntos", id).header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].velocidad").value(50.0))
                .andExpect(jsonPath("$[1].inclinacion").value(41.5))
                .andExpect(jsonPath("$[2].velocidad").value(112.0))
                .andExpect(jsonPath("$[1].hora").value("10:00:02"));
    }

    @Test
    void laCalidadDelGpsSeGuardaPeroNoSeManda() throws Exception {
        String token = registrarNuevo();
        // Solo el primer punto la trae: con el móvil o el firmware antiguo no llega
        String respuesta = mockMvc.perform(post("/api/rutas")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rutaJson("Con satélites").replaceFirst("\"latitud\"", "\"satelites\": 9, \"hdop\": 1.25, \"latitud\"")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(respuesta);

        var puntos = jdbc.queryForList("select satelites, hdop from datos where ruta_id = ? order by id", id);
        assertThat(puntos).hasSize(3);
        assertThat(puntos.get(0)).containsEntry("satelites", 9).containsEntry("hdop", 1.25);
        assertThat(puntos.get(1)).containsEntry("satelites", null).containsEntry("hdop", null);

        mockMvc.perform(get("/api/rutas/{id}/puntos", id).header("Authorization", bearer(token)))
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].satelites").doesNotExist())
                .andExpect(jsonPath("$[0].hdop").doesNotExist());
    }

    @Test
    void laDuracionTotalEsOpcional() throws Exception {
        String token = registrarNuevo();
        guardarRuta(token, "De la v1.4"); // no la manda
        mockMvc.perform(post("/api/rutas")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rutaJson("Con comida")
                                .replace("\"horaInicio\": \"10:00:00\"", "\"horaInicio\": \"12:00:00\"")
                                .replace("\"duracionSegundos\": 1800", "\"duracionSegundos\": 1800, \"duracionTotalSegundos\": 7200")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/rutas").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$[0].duracionSegundos").value(1800))
                .andExpect(jsonPath("$[0].duracionTotalSegundos").value(7200))
                .andExpect(jsonPath("$[1].duracionTotalSegundos").isEmpty());
    }

    @Test
    void editarNombreYDescripcion() throws Exception {
        String token = registrarNuevo();
        long id = guardarRuta(token, "Original");

        mockMvc.perform(put("/api/rutas/{id}", id)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"  Nuevo nombre  \", \"descripcion\": \"Con lluvia\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Nuevo nombre"))
                .andExpect(jsonPath("$.descripcion").value("Con lluvia"));
    }

    @Test
    void editarConNombreVacioDa400() throws Exception {
        String token = registrarNuevo();
        long id = guardarRuta(token, "Original");

        mockMvc.perform(put("/api/rutas/{id}", id)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"   \", \"descripcion\": \"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void borrarRutaLaEliminaConSusPuntos() throws Exception {
        String token = registrarNuevo();
        long id = guardarRuta(token, "Para borrar");

        mockMvc.perform(delete("/api/rutas/{id}", id).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());

        assertThat(rutaRepository.findById(id)).isEmpty();
        mockMvc.perform(get("/api/rutas/{id}/puntos", id).header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }

    @Test
    void rutaInexistenteDa404() throws Exception {
        String token = registrarNuevo();
        long idQueNoExiste = 999_999_999L;

        mockMvc.perform(get("/api/rutas/{id}/puntos", idQueNoExiste).header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/rutas/{id}", idQueNoExiste).header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }

    // ---------- Seguridad: nadie toca rutas ajenas ----------

    @Test
    void otroUsuarioNoPuedeVerLosPuntosDeMiRuta() throws Exception {
        long id = guardarRuta(registrarNuevo(), "Privada");
        String intruso = registrarNuevo();

        mockMvc.perform(get("/api/rutas/{id}/puntos", id).header("Authorization", bearer(intruso)))
                .andExpect(status().isForbidden());
    }

    @Test
    void otroUsuarioNoPuedeEditarMiRuta() throws Exception {
        long id = guardarRuta(registrarNuevo(), "Privada");
        String intruso = registrarNuevo();

        mockMvc.perform(put("/api/rutas/{id}", id)
                        .header("Authorization", bearer(intruso))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Hackeada\", \"descripcion\": \"\"}"))
                .andExpect(status().isForbidden());

        assertThat(rutaRepository.findById(id)).get()
                .extracting("nombre").isEqualTo("Privada");
    }

    @Test
    void otroUsuarioNoPuedeBorrarMiRuta() throws Exception {
        long id = guardarRuta(registrarNuevo(), "Privada");
        String intruso = registrarNuevo();

        mockMvc.perform(delete("/api/rutas/{id}", id).header("Authorization", bearer(intruso)))
                .andExpect(status().isForbidden());

        assertThat(rutaRepository.findById(id)).isPresent();
    }

    @Test
    void sinTokenNoSePuedeGuardarRuta() throws Exception {
        mockMvc.perform(post("/api/rutas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rutaJson("Anónima")))
                .andExpect(status().isUnauthorized());
    }

    // ---------- Subidas repetidas (la app reintenta si se corta la conexión) ----------

    private static String rutaConClave(String nombre, String clave) {
        return rutaJson(nombre).replaceFirst("\\{", "{ \"claveSubida\": \"" + clave + "\",");
    }

    @Test
    void subirDosVecesLaMismaRutaNoLaDuplica() throws Exception {
        String token = registrarNuevo();
        String clave = java.util.UUID.randomUUID().toString();
        String primera = postRuta(token, rutaConClave("Sin cobertura", clave))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String segunda = postRuta(token, rutaConClave("Sin cobertura", clave))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();

        assertThat(segunda).isEqualTo(primera);
        mockMvc.perform(get("/api/rutas").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].claveSubida").value(clave));
        mockMvc.perform(get("/api/rutas/{id}/puntos", primera).header("Authorization", bearer(token)))
                .andExpect(jsonPath("$", hasSize(3)));
    }

    /** La app la usa para reconocer una ruta que aún tiene en su cola. */
    @Test
    void alEditarTambienVuelveLaClave() throws Exception {
        String token = registrarNuevo();
        String clave = java.util.UUID.randomUUID().toString();
        String id = postRuta(token, rutaConClave("Con clave", clave))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        mockMvc.perform(put("/api/rutas/{id}", id).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\": \"Otro\", \"descripcion\": \"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claveSubida").value(clave));
    }

    @Test
    void laClaveDeOtroUsuarioNoDevuelveSuRuta() throws Exception {
        String clave = java.util.UUID.randomUUID().toString();
        String mia = postRuta(registrarNuevo(), rutaConClave("Mía", clave))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String suya = postRuta(registrarNuevo(), rutaConClave("Suya", clave))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(suya).isNotEqualTo(mia);
    }

    @Test
    void sinClaveCadaSubidaEsUnaRuta() throws Exception {
        String token = registrarNuevo(); // la v1.6 no la manda
        guardarRuta(token, "Una");
        guardarRuta(token, "Una");
        mockMvc.perform(get("/api/rutas").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void unaClaveDemasiadoLargaDa400() throws Exception {
        postRuta(registrarNuevo(), rutaConClave("Larga", "x".repeat(37))).andExpect(status().isBadRequest());
    }

    // ---------- Origen y lado de la tumbada ----------

    /** Ruta base sin origen ni lados, más los campos que se le pasen. */
    private static String rutaCon(String campos) {
        String base = rutaJson("Con origen")
                .replaceAll("\\s*\"origen\": \"[A-Z]+\",", "")
                .replaceAll("\\s*\"inclinacionMax(Izquierda|Derecha)\": [0-9.]+,", "");
        return base.replace("\"inclinacionMaxima\": 41.5,", "\"inclinacionMaxima\": 41.5," + campos);
    }

    private org.springframework.test.web.servlet.ResultActions postRuta(String token, String json) throws Exception {
        return mockMvc.perform(post("/api/rutas")
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    @Test
    void guardarRutaConOrigenYLados() throws Exception {
        String token = registrarNuevo();
        postRuta(token, rutaCon("\"origen\": \"MOVIL\", \"inclinacionMaxIzquierda\": 38.0, \"inclinacionMaxDerecha\": 41.5,"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/rutas").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].origen").value("MOVIL"))
                .andExpect(jsonPath("$[0].inclinacionMaxIzquierda").value(38.0))
                .andExpect(jsonPath("$[0].inclinacionMaxDerecha").value(41.5));
    }

    @Test
    void sinOrigenDa400() throws Exception {
        String token = registrarNuevo();
        long antes = rutaRepository.count();
        postRuta(token, rutaCon("\"inclinacionMaxIzquierda\": 38.0, \"inclinacionMaxDerecha\": 41.5,"))
                .andExpect(status().isBadRequest());
        assertThat(rutaRepository.count()).isEqualTo(antes);
    }

    @Test
    void sinLadosDa400() throws Exception {
        String token = registrarNuevo();
        long antes = rutaRepository.count();
        postRuta(token, rutaCon("\"origen\": \"DISPOSITIVO\", \"inclinacionMaxIzquierda\": 38.0,"))
                .andExpect(status().isBadRequest());
        assertThat(rutaRepository.count()).isEqualTo(antes);
    }

    @Test
    void ladoNegativoDa400() throws Exception {
        String token = registrarNuevo();
        long antes = rutaRepository.count();
        postRuta(token, rutaCon("\"origen\": \"MOVIL\", \"inclinacionMaxIzquierda\": -38.0, \"inclinacionMaxDerecha\": 41.5,"))
                .andExpect(status().isBadRequest());
        assertThat(rutaRepository.count()).isEqualTo(antes);
    }

    // ---------- Descripción más larga de lo que cabe ----------

    @Test
    void unaDescripcionLarguisimaSeRecortaYLaRutaNoSePierde() throws Exception {
        String token = registrarNuevo();
        mockMvc.perform(post("/api/rutas").header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                        .content(rutaJson("Larga").replace("Prueba", "a".repeat(300))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/rutas").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$[0].descripcion").value("a".repeat(255)));
    }

    @Test
    void alEditarTambienSeRecortaSinPartirUnEmoji() throws Exception {
        String token = registrarNuevo();
        long id = guardarRuta(token, "Larga");
        mockMvc.perform(put("/api/rutas/" + id).header("Authorization", bearer(token)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Larga\", \"descripcion\": \"" + "a".repeat(254) + "🏍🏍\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.descripcion").value("a".repeat(254)));
    }
}

package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.comunidad.MiembroService;
import com.jaime.trackifybackend.services.CorreoService;
import com.jaime.trackifybackend.services.ISubirArchivosService;
import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Lo que comparten los tests de la comunidad: entrar, seguir y publicar por la API, como hace la app. */
abstract class ComunidadTestBase extends ApiTestBase {

    static final double CASA = 37.0, LON = -6.5;

    @MockitoBean protected ISubirArchivosService almacen;
    @MockitoBean protected CorreoService correo;
    @Autowired protected JdbcTemplate jdbc;

    record Piloto(String email, String token, String nombre) {
    }

    static String nombreAleatorio() {
        // Solo letras: así un número del nombre no se confunde con un dato que no debe salir
        String hex = UUID.randomUUID().toString().replace("-", "").substring(0, 14);
        return "p" + hex.chars().mapToObj(c -> String.valueOf((char) (c <= '9' ? c - '0' + 'g' : c))).collect(Collectors.joining());
    }

    /** Con cuenta, pero sin haber entrado en la comunidad. */
    protected Piloto deFuera() throws Exception {
        String email = emailAleatorio();
        return new Piloto(email, registrar(email, "secreta123"), nombreAleatorio());
    }

    protected Piloto miembro() throws Exception {
        Piloto p = deFuera();
        entrar(p, p.nombre).andExpect(status().isOk());
        return p;
    }

    protected Piloto publico() throws Exception {
        Piloto p = miembro();
        pedir(p, "PUT", "/privacidad", "{\"publica\": true}").andExpect(status().isOk());
        return p;
    }

    protected ResultActions entrar(Piloto p, String nombre) throws Exception {
        return pedir(p, "POST", "/entrar", "{\"nombreUsuario\": \"%s\", \"mayorDe16\": true, \"normas\": %d}".formatted(nombre, MiembroService.VERSION_NORMAS));
    }

    protected ResultActions pedir(Piloto p, String metodo, String ruta) throws Exception {
        return pedir(p, metodo, ruta, null);
    }

    protected ResultActions pedir(Piloto p, String metodo, String ruta, String json) throws Exception {
        var peticion = request(HttpMethod.valueOf(metodo), "/api/comunidad" + ruta).header("Authorization", bearer(p.token));
        if (json != null) peticion.contentType(MediaType.APPLICATION_JSON).content(json);
        return mockMvc.perform(peticion);
    }

    protected String leer(Piloto p, String ruta) throws Exception {
        return pedir(p, "GET", ruta).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    protected void seguir(Piloto quien, Piloto aQuien) throws Exception {
        pedir(quien, "PUT", "/usuarios/" + aQuien.nombre + "/seguir").andExpect(status().isOk());
    }

    protected void seguirAceptado(Piloto quien, Piloto aQuien) throws Exception {
        seguir(quien, aQuien);
        pedir(aQuien, "PUT", "/solicitudes/" + quien.nombre).andExpect(status().isNoContent());
    }

    /** Guarda una ruta hacia el norte, un punto cada 111 m, y devuelve su id. */
    protected long rutaLarga(Piloto p, String nombre, int desde, int hasta) throws Exception {
        String puntos = IntStream.rangeClosed(desde, hasta).mapToObj(i -> String.format(Locale.US,
                "{\"latitud\": %.4f, \"longitud\": %.4f, \"velocidad\": 187.3, \"inclinacion\": 33.3, \"hora\": \"2026-12-08T13:37:00\"}",
                CASA + i * 0.001, LON)).collect(Collectors.joining(","));
        String json = """
                {"nombre": "%s", "descripcion": "Con curvas", "fecha": "2026-12-08", "horaInicio": "13:37:00", "horaFin": "14:49:01",
                 "distanciaKm": 42.4, "duracionSegundos": 4321, "duracionTotalSegundos": 5432, "velocidadMaxima": 187.3, "inclinacionMaxima": 41.5,
                 "origen": "MOVIL", "inclinacionMaxIzquierda": 30.5, "inclinacionMaxDerecha": 41.5, "puntos": [%s]}
                """.formatted(nombre, puntos);
        return Long.parseLong(mockMvc.perform(request(HttpMethod.POST, "/api/rutas").header("Authorization", bearer(p.token))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString().trim());
    }

    /** Publica la ruta y devuelve el id de la publicación. */
    protected long publicar(Piloto p, long rutaId, boolean inclinacion) throws Exception {
        String json = pedir(p, "PUT", "/rutas/" + rutaId + "/publicacion", "{\"ensenarInclinacion\": " + inclinacion + "}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    protected long publicarNueva(Piloto p, String nombre) throws Exception {
        return publicar(p, rutaLarga(p, nombre, 0, 40), true);
    }

    protected long sitio(Piloto p, double latitud, int distancia) throws Exception {
        String json = pedir(p, "POST", "/sitios-ocultos", String.format(Locale.US,
                "{\"nombre\": \"Casa\", \"latitud\": %f, \"longitud\": %f, \"distanciaM\": %d}", latitud, LON, distancia))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    protected String trazada(Piloto p, long publicacionId) throws Exception {
        return JsonPath.read(leer(p, "/publicaciones/" + publicacionId), "$.trazada");
    }

    /** Las latitudes que se ven en una trazada pública. */
    protected static List<Double> latitudes(String trazada) {
        return trazada.isEmpty() ? List.of()
                : java.util.Arrays.stream(trazada.split(";+")).map(p -> Double.parseDouble(p.split(",")[0])).toList();
    }

    protected long idDe(Piloto p) {
        return usuarioRepository.findByEmail(p.email).orElseThrow().getId();
    }

    protected void suspender(Piloto p) {
        assertThat(jdbc.update("update usuarios set comunidad_suspendida = true where id = ?", idDe(p))).isEqualTo(1);
    }
}

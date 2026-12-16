package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base de los tests de la API: arranca la aplicación completa contra H2 en memoria
 * y simula las peticiones HTTP que hace la app móvil.
 * Cada test usa correos aleatorios para no depender de los datos de otros tests.
 */
@SpringBootTest
@AutoConfigureMockMvc
abstract class ApiTestBase {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected UsuarioRepository usuarioRepository;

    protected static String emailAleatorio() {
        return "piloto-" + UUID.randomUUID() + "@test.com";
    }

    /**
     * Registra un usuario por la API, lo da por verificado (como si hubiera pulsado el enlace
     * del correo) e inicia sesión para devolver su token JWT.
     */
    protected String registrar(String email, String contrasenia) throws Exception {
        String json = """
                {"nombre": "Piloto", "email": "%s", "contrasenia": "%s"}
                """.formatted(email, contrasenia);
        mockMvc.perform(post("/api/auth/registro")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isCreated());

        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
        usuario.setVerificado(true);
        usuarioRepository.save(usuario);

        String respuesta = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "contrasenia": "%s"}
                                """.formatted(email, contrasenia)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(respuesta, "$.token");
    }

    protected String registrarNuevo() throws Exception {
        return registrar(emailAleatorio(), "secreta123");
    }

    protected static String bearer(String token) {
        return "Bearer " + token;
    }

    /** Ruta como la manda la app al pulsar Guardar (mismo formato de fechas y horas). */
    protected static String rutaJson(String nombre) {
        return """
                {
                  "nombre": "%s",
                  "descripcion": "Prueba",
                  "fecha": "2026-12-08",
                  "horaInicio": "10:00:00",
                  "horaFin": "10:30:00",
                  "distanciaKm": 25.4,
                  "duracionSegundos": 1800,
                  "velocidadMaxima": 112.0,
                  "inclinacionMaxima": 41.5,
                  "origen": "DISPOSITIVO",
                  "inclinacionMaxIzquierda": 30.0,
                  "inclinacionMaxDerecha": 41.5,
                  "puntos": [
                    {"latitud": 37.2614, "longitud": -6.9447, "velocidad": 50.0, "inclinacion": 12.0, "hora": "2026-12-08T10:00:00"},
                    {"latitud": 37.2700, "longitud": -6.9500, "velocidad": 80.0, "inclinacion": 41.5, "hora": "2026-12-08T10:00:02"},
                    {"latitud": 37.2800, "longitud": -6.9600, "velocidad": 112.0, "inclinacion": 20.0, "hora": "2026-12-08T10:00:04"}
                  ]
                }
                """.formatted(nombre);
    }

    /** Guarda una ruta con el token dado y devuelve su id. */
    protected long guardarRuta(String token, String nombre) throws Exception {
        String respuesta = mockMvc.perform(post("/api/rutas")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rutaJson(nombre)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(respuesta.trim());
    }
}

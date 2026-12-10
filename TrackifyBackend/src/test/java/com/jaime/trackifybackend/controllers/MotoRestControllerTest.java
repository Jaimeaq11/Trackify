package com.jaime.trackifybackend.controllers;

import com.jayway.jsonpath.JsonPath;
import com.jaime.trackifybackend.repositories.RutaRepository;
import com.jaime.trackifybackend.services.DispositivoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** "Mis motos" y vinculación de dispositivos desde la app (/api/motos, /api/dispositivos). */
class MotoRestControllerTest extends ApiTestBase {

    @Autowired
    private DispositivoService dispositivoService;

    @Autowired
    private RutaRepository rutaRepository;

    private long crearMoto(String token, String marca, String modelo) throws Exception {
        String json = """
                {"marca": "%s", "modelo": "%s", "apodo": "", "anio": 2021, "cilindrada": 689, "potencia": 73.4}
                """.formatted(marca, modelo);
        String respuesta = mockMvc.perform(post("/api/motos")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(respuesta, "$.id")).longValue();
    }

    /** Serie hexadecimal aleatoria de 6 caracteres (cada test usa la suya). */
    private static String serieAleatoria() {
        return String.format("%06X", new Random().nextInt(0xFFFFFF));
    }

    @Test
    void crearListarEditarYBorrarMoto() throws Exception {
        String token = registrarNuevo();
        long id = crearMoto(token, "Yamaha", "MT-07");

        mockMvc.perform(get("/api/motos").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].nombre").value("Yamaha MT-07"));

        mockMvc.perform(put("/api/motos/" + id).header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"marca\": \"Yamaha\", \"modelo\": \"MT-07\", \"apodo\": \"La Negra\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("La Negra"));

        mockMvc.perform(delete("/api/motos/" + id).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/motos").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void motoSinMarcaDa400() throws Exception {
        String token = registrarNuevo();
        mockMvc.perform(post("/api/motos").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"modelo\": \"MT-07\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void nadieVeNiTocaMotosAjenas() throws Exception {
        String duenio = registrarNuevo();
        String otro = registrarNuevo();
        long id = crearMoto(duenio, "Honda", "CB650R");

        mockMvc.perform(get("/api/motos/" + id).header("Authorization", bearer(otro)))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/motos/" + id).header("Authorization", bearer(otro)))
                .andExpect(status().isNotFound());
    }

    @Test
    void vincularDispositivoConPinYRutaSeGuardaEnLaMoto() throws Exception {
        String serie = serieAleatoria();
        dispositivoService.alta(serie, "123456", "test");
        String token = registrarNuevo();
        long motoId = crearMoto(token, "KTM", "Duke 390");

        // PIN incorrecto → 403
        mockMvc.perform(post("/api/dispositivos/vincular").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serie\": \"Trackify-%s\", \"pin\": \"000000\", \"motoId\": %d}".formatted(serie, motoId)))
                .andExpect(status().isForbidden());

        // PIN correcto → vinculado
        mockMvc.perform(post("/api/dispositivos/vincular").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serie\": \"trackify-%s\", \"pin\": \"123456\", \"motoId\": %d}".formatted(serie.toLowerCase(), motoId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.serie").value(serie))
                .andExpect(jsonPath("$.motoId").value(motoId));

        // La ruta grabada con ese dispositivo se asocia sola a la moto
        String ruta = rutaJson("Con dispositivo").replace("\"puntos\":", "\"dispositivoSerie\": \"" + serie + "\", \"puntos\":");
        String idRuta = mockMvc.perform(post("/api/rutas").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(ruta))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(rutaRepository.findById(Long.parseLong(idRuta)).orElseThrow().getMotoId()).isEqualTo(motoId);

        // Al borrar la moto la ruta se conserva, sin moto
        mockMvc.perform(delete("/api/motos/" + motoId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        assertThat(rutaRepository.findById(Long.parseLong(idRuta))).isPresent()
                .get().extracting(r -> r.getMotoId()).isNull();
    }

    @Test
    void unDispositivoVinculadoNoLoPuedeCogerOtraCuenta() throws Exception {
        String serie = serieAleatoria();
        dispositivoService.alta(serie, "654321", null);
        String a = registrarNuevo();
        String b = registrarNuevo();
        long motoA = crearMoto(a, "BMW", "R1250GS");
        long motoB = crearMoto(b, "Ducati", "Monster");
        String cuerpo = "{\"serie\": \"%s\", \"pin\": \"654321\", \"motoId\": %d}";

        mockMvc.perform(post("/api/dispositivos/vincular").header("Authorization", bearer(a))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo.formatted(serie, motoA)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/dispositivos/vincular").header("Authorization", bearer(b))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo.formatted(serie, motoB)))
                .andExpect(status().isConflict());

        // Si A lo desvincula, B ya puede
        mockMvc.perform(post("/api/dispositivos/" + serie + "/desvincular").header("Authorization", bearer(a)))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/dispositivos/vincular").header("Authorization", bearer(b))
                        .contentType(MediaType.APPLICATION_JSON).content(cuerpo.formatted(serie, motoB)))
                .andExpect(status().isOk());
    }

    @Test
    void dispositivoDesconocidoDa404() throws Exception {
        String token = registrarNuevo();
        long motoId = crearMoto(token, "Suzuki", "SV650");
        mockMvc.perform(post("/api/dispositivos/vincular").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"serie\": \"FFFFFF\", \"pin\": \"123456\", \"motoId\": %d}".formatted(motoId)))
                .andExpect(status().isNotFound());
    }
}

package com.jaime.trackifybackend.controllers.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Páginas públicas: descarga de la APK, 404 de verdad y login solo para páginas privadas. */
@SpringBootTest
@AutoConfigureMockMvc
class PublicoWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void descargarLlevaALaApkSinPedirLogin() throws Exception {
        mockMvc.perform(get("/descargar"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("https://example.com/trackify.apk"));
    }

    @Test
    void unaPaginaQueNoExisteDa404YNoMandaAlLogin() throws Exception {
        mockMvc.perform(get("/esto-no-existe"))
                .andExpect(status().isNotFound());
    }

    @Test
    void unaPaginaPrivadaSinSesionVaAlLogin() throws Exception {
        mockMvc.perform(get("/panel"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void privacidadEsPublica() throws Exception {
        mockMvc.perform(get("/privacidad")).andExpect(status().isOk());
    }

    @Test
    void lasNormasSonPublicasYEstanEnlazadas() throws Exception {
        mockMvc.perform(get("/normas")).andExpect(status().isOk())
                .andExpect(content().string(containsString("16 años")))
                .andExpect(content().string(containsString("no es una competición")));
        mockMvc.perform(get("/")).andExpect(content().string(containsString("href=\"/normas\"")));
    }

    @Test
    void laPrivacidadCuentaLoDeLaComunidad() throws Exception {
        mockMvc.perform(get("/privacidad"))
                .andExpect(content().string(not(containsString("tus rutas no son públicas"))))
                .andExpect(content().string(not(containsString("<p>Solo tú."))))
                .andExpect(content().string(containsString("sitios ocultos")))
                .andExpect(content().string(containsString("Brevo")))
                .andExpect(content().string(containsString("denuncia")));
    }

    @Test
    void laPrivacidadDiceQueLasRutasSePublicanAlGuardarlas() throws Exception {
        mockMvc.perform(get("/privacidad"))
                .andExpect(content().string(containsString("200 m")))
                .andExpect(content().string(containsString("se publican al guardarlas")))
                .andExpect(content().string(containsString("«Solo yo»")))
                .andExpect(content().string(not(containsString("ninguna ruta se publica sola"))));
    }
}

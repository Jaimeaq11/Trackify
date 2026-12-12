package com.jaime.trackifybackend.controllers.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
}

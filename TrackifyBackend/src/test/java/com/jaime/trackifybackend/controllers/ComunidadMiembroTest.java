package com.jaime.trackifybackend.controllers;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ComunidadMiembroTest extends ComunidadTestBase {

    @Test
    void nadieEstaDentroHastaQueEntraYEmpiezaConLaCuentaPrivada() throws Exception {
        Piloto p = deFuera();
        pedir(p, "GET", "").andExpect(status().isOk()).andExpect(jsonPath("$.dentro").value(false));

        entrar(p, p.nombre().toUpperCase()).andExpect(status().isOk());

        pedir(p, "GET", "").andExpect(jsonPath("$.dentro").value(true))
                .andExpect(jsonPath("$.nombreUsuario").value(p.nombre()))
                .andExpect(jsonPath("$.publica").value(false))
                .andExpect(jsonPath("$.normasPendientes").value(false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ab", "con espacio", "ñandu", "admin", "Trackify", "demasiado.largo.para.entrar", "", "raro%"})
    void nombresQueNoValen(String nombre) throws Exception {
        entrar(deFuera(), nombre).andExpect(status().isBadRequest());
    }

    @Test
    void elNombreEsUnicoSinContarMayusculas() throws Exception {
        Piloto primero = miembro();
        entrar(deFuera(), primero.nombre().toUpperCase()).andExpect(status().isBadRequest());

        Piloto otro = miembro();
        pedir(otro, "PUT", "/nombre-usuario", "{\"nombreUsuario\": \"" + primero.nombre() + "\"}").andExpect(status().isBadRequest());
        pedir(otro, "PUT", "/nombre-usuario", "{\"nombreUsuario\": \"" + otro.nombre() + "\"}").andExpect(status().isOk());
    }

    @Test
    void hacenFalta16AniosYLasNormas() throws Exception {
        Piloto p = deFuera();
        pedir(p, "POST", "/entrar", "{\"nombreUsuario\": \"%s\", \"mayorDe16\": false, \"normas\": 1}".formatted(p.nombre())).andExpect(status().isBadRequest());
        pedir(p, "POST", "/entrar", "{\"nombreUsuario\": \"%s\", \"mayorDe16\": true}".formatted(p.nombre())).andExpect(status().isBadRequest());
        pedir(p, "POST", "/entrar", "{}").andExpect(status().isBadRequest());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/feed", "/usuarios?buscar=pe", "/solicitudes", "/bloqueados", "/sitios-ocultos"})
    void sinEntrarNoSeVeNada(String ruta) throws Exception {
        pedir(deFuera(), "GET", ruta).andExpect(status().isForbidden());
        Piloto suspendido = miembro();
        suspender(suspendido);
        pedir(suspendido, "GET", ruta).andExpect(status().isForbidden());
    }

    @Test
    void siCambianLasNormasHayQueAceptarlasOtraVez() throws Exception {
        Piloto p = miembro();
        jdbc.update("update usuarios set normas_aceptadas = 0 where id = ?", idDe(p));

        pedir(p, "GET", "").andExpect(jsonPath("$.normasPendientes").value(true));
        pedir(p, "GET", "/feed").andExpect(status().isForbidden());
        pedir(p, "PUT", "/normas", "{\"normas\": 1}").andExpect(status().isOk());
        pedir(p, "GET", "/feed").andExpect(status().isOk());
    }

    @Test
    void unSuspendidoNoSeLibraSaliendoYVolviendoAEntrar() throws Exception {
        Piloto p = miembro();
        suspender(p);
        pedir(p, "DELETE", "/salir").andExpect(status().isNoContent());
        entrar(p, p.nombre()).andExpect(status().isForbidden());
    }

    @Test
    void alEntrarSeLimpiaLaFotoDePerfil() throws Exception {
        Piloto p = deFuera();
        jdbc.update("update usuarios set fotourl = 'http://almacen/perfiles/a.jpg' where id = ?", idDe(p));
        when(almacen.esNuestra("http://almacen/perfiles/a.jpg")).thenReturn(true);
        when(almacen.descargar("http://almacen/perfiles/a.jpg")).thenReturn(com.jaime.trackifybackend.services.LimpiaFotosTest.jpgConUbicacion(1));
        when(almacen.subir(any(byte[].class), eq("image/jpeg"), eq("perfiles"))).thenReturn("http://almacen/perfiles/b.jpg");

        entrar(p, p.nombre()).andExpect(status().isOk());

        verify(almacen).borrar("http://almacen/perfiles/a.jpg");
        org.assertj.core.api.Assertions.assertThat(usuarioRepository.findByEmail(p.email()).orElseThrow().getFotoURL()).endsWith("b.jpg");
    }

    @Test
    void siLaFotoDePerfilNoSePuedePrepararNoEntra() throws Exception {
        Piloto p = deFuera();
        jdbc.update("update usuarios set fotourl = 'http://almacen/perfiles/a.jpg' where id = ?", idDe(p));
        when(almacen.esNuestra("http://almacen/perfiles/a.jpg")).thenReturn(true);
        when(almacen.descargar(any())).thenThrow(new IOException("sin red"));

        entrar(p, p.nombre()).andExpect(status().is4xxClientError());
        pedir(p, "GET", "").andExpect(jsonPath("$.dentro").value(false));
    }
}

package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.comunidad.MiembroService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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

    private void comprobarLibre(Piloto p, String nombre, boolean libre) throws Exception {
        mockMvc.perform(get("/api/comunidad/nombre-libre").param("nombre", nombre).header("Authorization", bearer(p.token())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.libre").value(libre));
    }

    @Test
    void unNombreLibreSePuedePreguntarSinEstarDentro() throws Exception {
        Piloto p = deFuera();
        String cogido = miembro().nombre();

        comprobarLibre(p, p.nombre(), true);
        comprobarLibre(p, " " + p.nombre().toUpperCase() + " ", true);
        for (String nombre : List.of(cogido, cogido.toUpperCase(), "admin", "Trackify", "ab", "con espacio", "")) {
            comprobarLibre(p, nombre, false);
        }
        pedir(p, "GET", "").andExpect(jsonPath("$.dentro").value(false)).andExpect(jsonPath("$.nombreUsuario").isEmpty());
    }

    @Test
    void elMioCuentaComoLibre() throws Exception {
        Piloto p = miembro();
        comprobarLibre(p, p.nombre(), true);
        comprobarLibre(p, p.nombre().toUpperCase(), true);
    }

    @Test
    void sinSesionNoSePuedePreguntar() throws Exception {
        mockMvc.perform(get("/api/comunidad/nombre-libre").param("nombre", "pepe")).andExpect(status().isUnauthorized());
    }

    @Test
    void siDosVenLibreElMismoNombreSoloEntraUno() throws Exception {
        Piloto uno = deFuera(), otro = deFuera();
        String nombre = uno.nombre();
        comprobarLibre(uno, nombre, true);
        comprobarLibre(otro, nombre, true);

        CyclicBarrier salida = new CyclicBarrier(2);
        try (var hilos = Executors.newFixedThreadPool(2)) {
            var respuestas = List.of(uno, otro).stream().map(p -> hilos.submit((Callable<Integer>) () -> {
                salida.await();
                return entrar(p, nombre).andReturn().getResponse().getStatus();
            })).toList();
            assertThat(List.of(respuestas.get(0).get(), respuestas.get(1).get())).containsExactlyInAnyOrder(200, 400);
        }
    }

    @Test
    void seEntraConLaCuentaPublicaSiSePide() throws Exception {
        Piloto p = deFuera();
        pedir(p, "POST", "/entrar", "{\"nombreUsuario\": \"%s\", \"mayorDe16\": true, \"normas\": %d, \"publica\": true}".formatted(p.nombre(), MiembroService.VERSION_NORMAS))
                .andExpect(status().isOk()).andExpect(jsonPath("$.publica").value(true));
        pedir(p, "GET", "").andExpect(jsonPath("$.publica").value(true));
    }

    @Test
    void sinDecirNadaNacePrivada() throws Exception {
        Piloto p = deFuera();
        entrar(p, p.nombre()).andExpect(status().isOk()).andExpect(jsonPath("$.publica").value(false));
        pedir(p, "GET", "").andExpect(jsonPath("$.publica").value(false));
    }

    @Test
    void hacenFalta16AniosYLasNormas() throws Exception {
        Piloto p = deFuera();
        pedir(p, "POST", "/entrar", "{\"nombreUsuario\": \"%s\", \"mayorDe16\": false, \"normas\": %d}".formatted(p.nombre(), MiembroService.VERSION_NORMAS)).andExpect(status().isBadRequest());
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
        pedir(p, "PUT", "/normas", "{\"normas\": %d}".formatted(MiembroService.VERSION_NORMAS)).andExpect(status().isOk());
        pedir(p, "GET", "/feed").andExpect(status().isOk());
    }

    /** La 1 decía que ninguna ruta se publicaba sola. */
    @Test
    void quienAceptoLasNormas1NoPublicaHastaAceptarLasNuevas() throws Exception {
        Piloto p = miembro();
        long ruta = rutaLarga(p, "Mía", 0, 40);
        jdbc.update("update usuarios set normas_aceptadas = 1 where id = ?", idDe(p));

        pedir(p, "GET", "").andExpect(jsonPath("$.normasPendientes").value(true));
        pedir(p, "PUT", "/rutas/" + ruta + "/publicacion", "{\"ensenarInclinacion\": true}").andExpect(status().isForbidden());
        pedir(p, "PUT", "/normas", "{\"normas\": 1}").andExpect(status().isBadRequest());
        pedir(p, "PUT", "/normas", "{\"normas\": 2}").andExpect(status().isOk());
        publicar(p, ruta, true);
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

    // ---------- Visibilidad de las rutas nuevas ----------

    @Test
    void laVisibilidadDeLasRutasNuevasVaConLaCuenta() throws Exception {
        Piloto p = miembro(), otro = miembro();
        pedir(p, "GET", "").andExpect(jsonPath("$.visibilidadNuevas").isEmpty()); // aún no ha elegido

        pedir(p, "PUT", "/visibilidad", "{\"publicar\": false, \"ensenarInclinacion\": true}").andExpect(status().isOk());

        pedir(p, "GET", "").andExpect(jsonPath("$.visibilidadNuevas.publicar").value(false))
                .andExpect(jsonPath("$.visibilidadNuevas.ensenarInclinacion").value(true));
        pedir(otro, "GET", "").andExpect(jsonPath("$.visibilidadNuevas").isEmpty());
    }

    @Test
    void alSalirYVolverSigueEnSoloYo() throws Exception {
        Piloto p = miembro();
        pedir(p, "PUT", "/visibilidad", "{\"publicar\": false, \"ensenarInclinacion\": false}").andExpect(status().isOk());
        pedir(p, "DELETE", "/salir").andExpect(status().isNoContent());
        entrar(p, p.nombre()).andExpect(jsonPath("$.visibilidadNuevas.publicar").value(false));
    }

    @Test
    void laVisibilidadAMediasNoSeGuarda() throws Exception {
        Piloto p = miembro();
        pedir(p, "PUT", "/visibilidad", "{\"publicar\": true}").andExpect(status().isBadRequest());
        pedir(p, "GET", "").andExpect(jsonPath("$.visibilidadNuevas").isEmpty());
    }
}

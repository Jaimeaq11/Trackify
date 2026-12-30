package com.jaime.trackifybackend.controllers;

import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SeguirTest extends ComunidadTestBase {

    @Test
    void aUnaCuentaPublicaSeLaSigueAlMomento() throws Exception {
        Piloto autor = publico(), otro = miembro();
        pedir(otro, "PUT", "/usuarios/" + autor.nombre() + "/seguir").andExpect(jsonPath("$.relacion").value("SIGUIENDO"));
    }

    @Test
    void enUnaPrivadaHayQueAceptarYSeguirDosVecesNoDuplica() throws Exception {
        Piloto autor = miembro(), otro = miembro();
        pedir(otro, "PUT", "/usuarios/" + autor.nombre() + "/seguir").andExpect(jsonPath("$.relacion").value("SOLICITADO"));
        pedir(otro, "PUT", "/usuarios/" + autor.nombre() + "/seguir").andExpect(jsonPath("$.relacion").value("SOLICITADO"));

        pedir(autor, "GET", "").andExpect(jsonPath("$.solicitudes").value(1));
        pedir(autor, "GET", "/solicitudes").andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].nombreUsuario").value(otro.nombre()));
        cuentas(autor, 0, 0);

        pedir(autor, "PUT", "/solicitudes/" + otro.nombre()).andExpect(status().isNoContent());
        pedir(autor, "PUT", "/solicitudes/" + otro.nombre()).andExpect(status().isNoContent());

        relacion(otro, autor, "SIGUIENDO");
        relacion(autor, otro, "NINGUNA");
        relacion(autor, autor, "YO");
        cuentas(autor, 1, 0);
        cuentas(otro, 0, 1);
        pedir(autor, "GET", "/usuarios/" + autor.nombre() + "/seguidores").andExpect(jsonPath("$[0].nombreUsuario").value(otro.nombre()));
        pedir(otro, "GET", "/usuarios/" + otro.nombre() + "/seguidos").andExpect(jsonPath("$[0].relacion").value("SIGUIENDO"));
    }

    @Test
    void rechazarCancelarYQuitar() throws Exception {
        Piloto autor = miembro(), otro = miembro();
        seguir(otro, autor);
        pedir(autor, "DELETE", "/solicitudes/" + otro.nombre()).andExpect(status().isNoContent());
        relacion(otro, autor, "NINGUNA");
        pedir(autor, "PUT", "/solicitudes/" + otro.nombre()).andExpect(status().isNotFound());

        seguir(otro, autor);
        pedir(otro, "DELETE", "/usuarios/" + autor.nombre() + "/seguir").andExpect(status().isOk());
        pedir(autor, "GET", "/solicitudes").andExpect(jsonPath("$", hasSize(0)));

        seguirAceptado(otro, autor);
        // Rechazar no echa a quien ya es seguidor: para eso está quitar
        pedir(autor, "DELETE", "/solicitudes/" + otro.nombre()).andExpect(status().isNoContent());
        relacion(otro, autor, "SIGUIENDO");
        pedir(autor, "DELETE", "/seguidores/" + otro.nombre()).andExpect(status().isNoContent());
        relacion(otro, autor, "NINGUNA");
    }

    @Test
    void nadieSeSigueNiSeBloqueaASiMismo() throws Exception {
        Piloto p = miembro();
        pedir(p, "PUT", "/usuarios/" + p.nombre() + "/seguir").andExpect(status().isBadRequest());
        pedir(p, "PUT", "/usuarios/" + p.nombre() + "/bloquear").andExpect(status().isBadRequest());
        pedir(p, "PUT", "/usuarios/no.existe/seguir").andExpect(status().isNotFound());
    }

    @Test
    void pasarAPublicaAceptaLasPendientesYAPrivadaConservaLosSeguidores() throws Exception {
        Piloto autor = miembro(), otro = miembro();
        seguir(otro, autor);
        pedir(autor, "PUT", "/privacidad", "{\"publica\": true}").andExpect(status().isOk());
        relacion(otro, autor, "SIGUIENDO");
        pedir(autor, "PUT", "/privacidad", "{\"publica\": false}").andExpect(status().isOk());
        relacion(otro, autor, "SIGUIENDO");
        pedir(autor, "PUT", "/privacidad", "{}").andExpect(status().isBadRequest());
    }

    @Test
    void bloquearBorraSeguimientosYMeGustaDeLosDosLados() throws Exception {
        Piloto a = publico(), b = publico(), testigo = miembro();
        seguir(a, b);
        seguir(b, a);
        long deA = publicarNueva(a, "A"), deB = publicarNueva(b, "B");
        pedir(a, "PUT", "/publicaciones/" + deB + "/me-gusta");
        pedir(b, "PUT", "/publicaciones/" + deA + "/me-gusta");

        pedir(a, "PUT", "/usuarios/" + b.nombre() + "/bloquear").andExpect(status().isNoContent());
        pedir(a, "PUT", "/usuarios/" + b.nombre() + "/bloquear").andExpect(status().isNoContent());

        pedir(testigo, "GET", "/publicaciones/" + deA).andExpect(jsonPath("$.meGusta").value(0));
        pedir(testigo, "GET", "/publicaciones/" + deB).andExpect(jsonPath("$.meGusta").value(0));
        cuentas(a, 0, 0);
        cuentas(b, 0, 0);
        pedir(b, "PUT", "/usuarios/" + a.nombre() + "/seguir").andExpect(status().isNotFound());
        pedir(a, "GET", "/usuarios?buscar=" + b.nombre()).andExpect(jsonPath("$", hasSize(0)));
        pedir(b, "GET", "/usuarios?buscar=" + a.nombre()).andExpect(jsonPath("$", hasSize(0)));
        pedir(a, "GET", "/bloqueados").andExpect(jsonPath("$", hasSize(1)));
        pedir(b, "GET", "/bloqueados").andExpect(jsonPath("$", hasSize(0)));

        // Quien está bloqueado no se libra saliendo y volviendo a entrar
        pedir(b, "DELETE", "/salir").andExpect(status().isNoContent());
        entrar(b, b.nombre()).andExpect(status().isOk());
        pedir(b, "GET", "/usuarios/" + a.nombre()).andExpect(status().isNotFound());
    }

    /** Con mala conexión la app puede mandar lo mismo varias veces a la vez. */
    @Test
    void variosToquesALaVezNiFallanNiDuplican() throws Exception {
        Piloto autor = publico(), otro = miembro();
        long pub = publicarNueva(autor, "Buena"), ruta = rutaLarga(autor, "Otra", 0, 40);

        aLaVez(204, () -> pedir(otro, "PUT", "/publicaciones/" + pub + "/me-gusta"));
        aLaVez(200, () -> pedir(otro, "PUT", "/usuarios/" + autor.nombre() + "/seguir"));
        aLaVez(200, () -> pedir(autor, "PUT", "/rutas/" + ruta + "/publicacion", "{\"ensenarInclinacion\": true}"));

        pedir(otro, "GET", "/publicaciones/" + pub).andExpect(jsonPath("$.meGusta").value(1));
        cuentas(autor, 1, 0);
        pedir(otro, "GET", "/usuarios/" + autor.nombre()).andExpect(jsonPath("$.rutas").value(2));

        aLaVez(204, () -> pedir(autor, "PUT", "/usuarios/" + otro.nombre() + "/bloquear"));
        pedir(autor, "GET", "/bloqueados").andExpect(jsonPath("$", hasSize(1)));
    }

    private void aLaVez(int esperado, java.util.concurrent.Callable<org.springframework.test.web.servlet.ResultActions> peticion) throws Exception {
        try (var hilos = java.util.concurrent.Executors.newFixedThreadPool(6)) {
            for (var r : hilos.invokeAll(java.util.Collections.nCopies(6, peticion))) r.get().andExpect(status().is(esperado));
        }
    }

    @Test
    void buscar() throws Exception {
        Piloto p = miembro(), otro = miembro();
        pedir(p, "GET", "/usuarios?buscar=@" + otro.nombre().toUpperCase()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].relacion").value("NINGUNA"));
        for (String nada : new String[]{"%%", "__", "%25%25", "p"}) {
            mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/comunidad/usuarios")
                            .param("buscar", nada).header("Authorization", bearer(p.token())))
                    .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        }
        Piloto fuera = deFuera();
        pedir(p, "GET", "/usuarios?buscar=" + fuera.email()).andExpect(jsonPath("$", hasSize(0)));
        for (int i = 0; i < 21; i++) miembro(); // todos se llaman "Piloto"
        pedir(p, "GET", "/usuarios?buscar=piloto").andExpect(jsonPath("$", hasSize(20)));
    }

    private void relacion(Piloto mira, Piloto aQuien, String esperada) throws Exception {
        pedir(mira, "GET", "/usuarios/" + aQuien.nombre()).andExpect(jsonPath("$.relacion").value(esperada));
    }

    private void cuentas(Piloto p, int seguidores, int seguidos) throws Exception {
        pedir(p, "GET", "/usuarios/" + p.nombre()).andExpect(jsonPath("$.seguidores").value(seguidores)).andExpect(jsonPath("$.seguidos").value(seguidos));
    }
}

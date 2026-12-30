package com.jaime.trackifybackend.controllers;

import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Quién puede ver qué, por todas las puertas: perfil, publicaciones, listas y "me gusta". */
class AccesoComunidadTest extends ComunidadTestBase {

    private static final int SI = 200, NO = 404, FUERA = 403;

    @Test
    void cuentaPrivada() throws Exception {
        Piloto autor = miembro(), seguidor = miembro(), pendiente = miembro();
        seguirAceptado(seguidor, autor);
        seguir(pendiente, autor);
        long pub = publicarNueva(autor, "Privada");

        ve(autor, autor, pub, SI, SI);
        ve(seguidor, autor, pub, SI, SI);
        ve(pendiente, autor, pub, SI, NO);
        ve(miembro(), autor, pub, SI, NO);
        ve(deFuera(), autor, pub, FUERA, FUERA);
    }

    @Test
    void cuentaPublica() throws Exception {
        Piloto autor = publico(), seguidor = miembro();
        seguir(seguidor, autor);
        long pub = publicarNueva(autor, "Publica");

        ve(seguidor, autor, pub, SI, SI);
        ve(miembro(), autor, pub, SI, SI);
        ve(deFuera(), autor, pub, FUERA, FUERA);
    }

    @Test
    void elBloqueoTapaEnLosDosSentidos() throws Exception {
        Piloto autor = publico(), bloqueado = publico();
        long pub = publicarNueva(autor, "A"), suya = publicarNueva(bloqueado, "B");
        pedir(autor, "PUT", "/usuarios/" + bloqueado.nombre() + "/bloquear").andExpect(status().isNoContent());

        ve(bloqueado, autor, pub, NO, NO);
        ve(autor, bloqueado, suya, NO, NO);

        pedir(autor, "DELETE", "/usuarios/" + bloqueado.nombre() + "/bloquear").andExpect(status().isNoContent());
        ve(bloqueado, autor, pub, SI, SI);
    }

    @Test
    void unaCuentaSuspendidaOBloqueadaPorUnAdminDesaparece() throws Exception {
        Piloto suspendido = publico(), vetado = publico(), otro = miembro();
        seguir(otro, suspendido);
        long a = publicarNueva(suspendido, "A"), b = publicarNueva(vetado, "B");
        suspender(suspendido);
        jdbc.update("update usuarios set bloqueado = true where id = ?", idDe(vetado));

        ve(otro, suspendido, a, NO, NO);
        ve(otro, vetado, b, NO, NO);
        ve(suspendido, otro, a, FUERA, FUERA);
        pedir(otro, "GET", "/feed").andExpect(jsonPath("$.publicaciones").isEmpty());
        pedir(otro, "GET", "/usuarios?buscar=" + suspendido.nombre()).andExpect(jsonPath("$").isEmpty());
    }

    private void ve(Piloto mira, Piloto autor, long pub, int perfil, int publicacion) throws Exception {
        pedir(mira, "GET", "/usuarios/" + autor.nombre()).andExpect(status().is(perfil));
        if (perfil == SI) pedir(mira, "GET", "/usuarios/" + autor.nombre()).andExpect(jsonPath("$.puedeVer").value(publicacion == SI));
        for (String lista : new String[]{"/publicaciones", "/seguidores", "/seguidos"}) {
            pedir(mira, "GET", "/usuarios/" + autor.nombre() + lista).andExpect(status().is(publicacion));
        }
        pedir(mira, "GET", "/publicaciones/" + pub).andExpect(status().is(publicacion));
        pedir(mira, "PUT", "/publicaciones/" + pub + "/me-gusta").andExpect(status().is(publicacion == SI ? 204 : publicacion));
        if (mira != autor) pedir(mira, "GET", "/publicaciones/" + pub + "/me-gusta").andExpect(status().is(publicacion == FUERA ? FUERA : NO));
    }
}

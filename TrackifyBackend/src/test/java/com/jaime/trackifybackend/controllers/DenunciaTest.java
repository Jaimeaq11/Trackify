package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.comunidad.DenunciaService;
import com.jaime.trackifybackend.comunidad.modelos.Denuncia;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Denuncias, y que al borrar o salir no quede nada ni falle por los datos enlazados. */
class DenunciaTest extends ComunidadTestBase {

    @Autowired private DenunciaService denuncias;

    @Test
    void laPublicacionDenunciadaDesapareceSoloParaQuienDenuncia() throws Exception {
        Piloto autor = publico(), quien = miembro(), otro = miembro();
        seguir(quien, autor);
        long pub = publicarNueva(autor, "Fea");
        denunciar(quien, pub).andExpect(status().isNoContent());
        denunciar(quien, pub).andExpect(status().isNoContent());

        assertThat(de(autor)).hasSize(1);
        assertThat(de(autor).getFirst().getTexto()).contains("Fea", "Con curvas");
        verify(correo, atLeastOnce()).enviarDenuncia(eq("admin@gmail.com"), anyString(), contains("/admin/denuncias"));
        pedir(quien, "GET", "/publicaciones/" + pub).andExpect(status().isNotFound());
        pedir(quien, "GET", "/feed").andExpect(jsonPath("$.publicaciones", hasSize(0)));
        pedir(quien, "GET", "/usuarios/" + autor.nombre() + "/publicaciones").andExpect(jsonPath("$.publicaciones", hasSize(0)));
        pedir(otro, "GET", "/publicaciones/" + pub).andExpect(status().isOk());
    }

    @Test
    void siFallaElCorreoSeGuardaIgual() throws Exception {
        doThrow(new IllegalStateException("sin correo")).when(correo).enviarDenuncia(anyString(), anyString(), anyString());
        Piloto malo = miembro(), quien = miembro();
        denunciarCuenta(quien, malo).andExpect(status().isNoContent());
        denunciarCuenta(quien, malo).andExpect(status().isNoContent());
        assertThat(de(malo)).hasSize(1);
    }

    @Test
    void denunciasMalHechas() throws Exception {
        Piloto autor = publico(), quien = miembro();
        long privada = publicarNueva(miembro(), "Privada");
        denunciar(quien, privada).andExpect(status().isNotFound());
        pedir(quien, "POST", "/denuncias", "{\"motivo\": \"SPAM\"}").andExpect(status().isBadRequest());
        pedir(quien, "POST", "/denuncias", "{\"nombreUsuario\": \"" + autor.nombre() + "\"}").andExpect(status().isBadRequest());
        pedir(quien, "POST", "/denuncias", "{\"nombreUsuario\": \"" + quien.nombre() + "\", \"motivo\": \"SPAM\"}").andExpect(status().isBadRequest());
        pedir(quien, "POST", "/denuncias", "{\"nombreUsuario\": \"" + autor.nombre() + "\", \"motivo\": \"SPAM\", \"comentario\": \"" + "a".repeat(501) + "\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void retirarSuspenderDesestimarYReadmitir() throws Exception {
        Piloto autor = publico(), a = miembro(), b = miembro();
        long pub = publicarNueva(autor, "Fea");
        denunciar(a, pub);
        denunciar(b, pub);

        denuncias.retirar(de(autor).getFirst().getId());
        assertThat(de(autor)).as("se resuelven las dos").isEmpty();
        pedir(autor, "GET", "/publicaciones/" + pub).andExpect(status().isNotFound());

        denunciarCuenta(a, autor);
        denuncias.desestimar(de(autor).getFirst().getId());
        pedir(a, "GET", "/usuarios/" + autor.nombre()).andExpect(status().isOk());

        denunciarCuenta(b, autor);
        denuncias.suspender(de(autor).getFirst().getId());
        pedir(a, "GET", "/usuarios/" + autor.nombre()).andExpect(status().isNotFound());
        pedir(autor, "GET", "/feed").andExpect(status().isForbidden());
        denuncias.readmitir(usuarioRepository.findByEmail(autor.email()).orElseThrow());
        pedir(autor, "GET", "/feed").andExpect(status().isOk());
    }

    @Test
    void salirBorraTodoMenosLasRutas() throws Exception {
        Piloto p = conDeTodo();
        pedir(p, "DELETE", "/salir").andExpect(status().isNoContent());

        assertThat(restos(p)).isZero();
        pedir(p, "GET", "").andExpect(jsonPath("$.dentro").value(false));
        mockMvc.perform(request(HttpMethod.GET, "/api/rutas").header("Authorization", bearer(p.token()))).andExpect(jsonPath("$", hasSize(1)));
        assertThat(de(p.nombre())).as("la denuncia contra esa cuenta sigue").isNotEmpty();
    }

    @Test
    void borrarLaRutaSeLlevaSuPublicacion() throws Exception {
        Piloto p = conDeTodo();
        long ruta = jdbc.queryForObject("select id from ruta where usuario_id = ?", Long.class, idDe(p));
        mockMvc.perform(request(HttpMethod.DELETE, "/api/rutas/" + ruta).header("Authorization", bearer(p.token()))).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("select count(*) from publicacion where ruta_id = ?", Integer.class, ruta)).isZero();
        assertThat(de(p.nombre())).isNotEmpty();
    }

    @Test
    void borrarLaCuentaNoFallaNiDejaRestos() throws Exception {
        Piloto p = conDeTodo();
        long id = idDe(p);
        mockMvc.perform(request(HttpMethod.DELETE, "/api/usuario").header("Authorization", bearer(p.token()))).andExpect(status().isNoContent());

        assertThat(usuarioRepository.findById(id)).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from bloqueo where bloqueador_id = ? or bloqueado_id = ?", Integer.class, id, id)).isZero();
        assertThat(de(p.nombre())).isNotEmpty();
    }

    /** Alguien con publicación, sitio, seguidores, seguidos, "me gusta", bloqueos y denuncias en los dos sentidos. */
    private Piloto conDeTodo() throws Exception {
        Piloto p = publico(), otro = publico(), malo = miembro();
        sitio(p, CASA, 1500);
        long suya = publicarNueva(p, "Suya"), ajena = publicarNueva(otro, "Ajena"), ajena2 = publicarNueva(otro, "Ajena 2");
        seguir(p, otro);
        seguir(otro, p);
        pedir(p, "PUT", "/publicaciones/" + ajena + "/me-gusta").andExpect(status().isNoContent());
        pedir(otro, "PUT", "/publicaciones/" + suya + "/me-gusta").andExpect(status().isNoContent());
        denunciar(p, ajena2).andExpect(status().isNoContent());
        denunciar(otro, suya).andExpect(status().isNoContent());
        denunciarCuenta(malo, p).andExpect(status().isNoContent());
        pedir(p, "PUT", "/usuarios/" + malo.nombre() + "/bloquear").andExpect(status().isNoContent());
        return p;
    }

    private int restos(Piloto p) {
        long id = idDe(p);
        return jdbc.queryForObject("""
                select (select count(*) from publicacion where autor_id = ?) + (select count(*) from sitio_oculto where usuario_id = ?)
                 + (select count(*) from seguimiento where seguidor_id = ? or seguido_id = ?) + (select count(*) from me_gusta where usuario_id = ?)
                """, Integer.class, id, id, id, id, id);
    }

    private List<Denuncia> de(Piloto p) {
        return de(p.nombre());
    }

    private List<Denuncia> de(String nombre) {
        return denuncias.pendientes().stream().filter(d -> d.getNombreDenunciado().equals(nombre)).toList();
    }

    private org.springframework.test.web.servlet.ResultActions denunciar(Piloto p, long pub) throws Exception {
        return pedir(p, "POST", "/denuncias", "{\"publicacionId\": " + pub + ", \"motivo\": \"CONDUCCION_PELIGROSA\", \"comentario\": \"Mal\"}");
    }

    private org.springframework.test.web.servlet.ResultActions denunciarCuenta(Piloto p, Piloto a) throws Exception {
        return pedir(p, "POST", "/denuncias", "{\"nombreUsuario\": \"" + a.nombre() + "\", \"motivo\": \"ACOSO\"}");
    }
}

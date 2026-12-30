package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.comunidad.DenunciaService;
import com.jaime.trackifybackend.comunidad.modelos.Denuncia;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** La pestaña Denuncias del panel de administración. */
class AdminDenunciasTest extends ComunidadTestBase {

    @Autowired private DenunciaService denuncias;

    @Test
    void unPilotoNoEntraNiModera() throws Exception {
        Piloto autor = publico(), quien = miembro();
        long id = denunciarNueva(quien, autor, "Fea");
        mockMvc.perform(get("/admin/denuncias").with(user(quien.email()).roles("USUARIO"))).andExpect(status().isForbidden());
        for (String que : List.of("retirar", "suspender", "desestimar")) {
            mockMvc.perform(post("/admin/denuncias/" + id + "/" + que).with(user(quien.email()).roles("USUARIO")).with(csrf()))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(post("/admin/usuarios/" + idDe(autor) + "/readmitir").with(user(quien.email()).roles("USUARIO")).with(csrf()))
                .andExpect(status().isForbidden());
        assertThat(de(autor)).hasSize(1);
    }

    @Test
    void elTextoDenunciadoSaleEscapado() throws Exception {
        Piloto autor = publico(), quien = miembro();
        denunciarNueva(quien, autor, "<script>alert(1)</script>");
        ver("/admin/denuncias")
                .andExpect(content().string(containsString("@" + autor.nombre())))
                .andExpect(content().string(containsString("&lt;script&gt;alert(1)")))
                .andExpect(content().string(not(containsString("<script>alert(1)"))));
    }

    @Test
    void retirarQuitaLaPublicacionYDejaLaRuta() throws Exception {
        Piloto autor = publico(), quien = miembro();
        long id = denunciarNueva(quien, autor, "Fea");
        moderar(id, "retirar").andExpect(redirectedUrl("/admin/denuncias"));
        assertThat(de(autor)).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from publicacion where autor_id = ?", Integer.class, idDe(autor))).isZero();
        assertThat(jdbc.queryForObject("select count(*) from ruta where usuario_id = ?", Integer.class, idDe(autor))).isEqualTo(1);
        moderar(id, "retirar").andExpect(flash().attributeExists("error"));
    }

    @Test
    void suspenderYReadmitir() throws Exception {
        Piloto autor = publico(), quien = miembro();
        moderar(denunciarNueva(quien, autor, "Fea"), "suspender").andExpect(flash().attributeExists("aviso"));
        pedir(autor, "GET", "/feed").andExpect(status().isForbidden());
        ver("/admin/usuarios/" + idDe(autor)).andExpect(content().string(containsString("Readmitir")));

        admin("/admin/usuarios/" + idDe(autor) + "/readmitir").andExpect(redirectedUrl("/admin/usuarios/" + idDe(autor)));
        pedir(autor, "GET", "/feed").andExpect(status().isOk());
        ver("/admin/usuarios/" + idDe(autor)).andExpect(content().string(not(containsString("Readmitir"))));
    }

    @Test
    void desestimarNoTocaNada() throws Exception {
        Piloto autor = publico(), quien = miembro();
        moderar(denunciarNueva(quien, autor, "Normal"), "desestimar");
        assertThat(de(autor)).isEmpty();
        pedir(autor, "GET", "/feed").andExpect(jsonPath("$.publicaciones.length()").value(1));
    }

    @Test
    void siLaCuentaDenunciadaYaNoExisteLaPaginaSeAbre() throws Exception {
        Piloto autor = publico(), quien = miembro();
        long id = denunciarNueva(quien, autor, "Fea"), autorId = idDe(autor);
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/usuario")
                .header("Authorization", "Bearer " + autor.token())).andExpect(status().is2xxSuccessful());
        ver("/admin/denuncias").andExpect(content().string(containsString("@" + autor.nombre())))
                .andExpect(content().string(not(containsString("/admin/usuarios/" + autorId + "\""))));
        moderar(id, "desestimar").andExpect(flash().attributeExists("aviso"));
    }

    private long denunciarNueva(Piloto quien, Piloto autor, String nombre) throws Exception {
        long pub = publicarNueva(autor, nombre);
        pedir(quien, "POST", "/denuncias", "{\"publicacionId\": " + pub + ", \"motivo\": \"SPAM\", \"comentario\": \"Mira esto\"}")
                .andExpect(status().isNoContent());
        return de(autor).getFirst().getId();
    }

    private List<Denuncia> de(Piloto p) {
        return denuncias.pendientes().stream().filter(d -> d.getNombreDenunciado().equals(p.nombre())).toList();
    }

    private ResultActions ver(String ruta) throws Exception {
        return mockMvc.perform(get(ruta).with(user("admin@gmail.com").roles("ADMIN"))).andExpect(status().isOk());
    }

    private ResultActions moderar(long id, String que) throws Exception {
        return admin("/admin/denuncias/" + id + "/" + que);
    }

    private ResultActions admin(String ruta) throws Exception {
        return mockMvc.perform(post(ruta).with(user("admin@gmail.com").roles("ADMIN")).with(csrf())).andExpect(status().is3xxRedirection());
    }
}

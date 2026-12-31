package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.services.LimpiaFotosTest;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PublicacionTest extends ComunidadTestBase {

    @Autowired private EntityManagerFactory emf;

    @Test
    void nadaSePublicaSolo() throws Exception {
        Piloto p = publico(), otro = miembro();
        long ruta = rutaLarga(p, "Mía", 0, 40);
        pedir(p, "GET", "/rutas/" + ruta + "/publicacion").andExpect(jsonPath("$.publicada").value(false))
                .andExpect(jsonPath("$.ensenarInclinacion").isEmpty());
        pedir(otro, "GET", "/usuarios/" + p.nombre() + "/publicaciones").andExpect(jsonPath("$.publicaciones", hasSize(0)));
        pedir(otro, "GET", "/usuarios/" + p.nombre()).andExpect(jsonPath("$.rutas").value(0)).andExpect(jsonPath("$.km").doesNotExist());

        publicar(p, ruta, true);
        pedir(p, "GET", "/rutas/" + ruta + "/publicacion").andExpect(jsonPath("$.publicada").value(true))
                .andExpect(jsonPath("$.ensenarInclinacion").value(true));
        pedir(otro, "GET", "/usuarios/" + p.nombre()).andExpect(jsonPath("$.rutas").value(1)).andExpect(jsonPath("$.km").doesNotExist());
    }

    @Test
    void nadiePublicaLaRutaDeOtro() throws Exception {
        long ajena = rutaLarga(miembro(), "Ajena", 0, 40);
        Piloto p = miembro();
        pedir(p, "PUT", "/rutas/" + ajena + "/publicacion", "{\"ensenarInclinacion\": true}").andExpect(status().isNotFound());
        pedir(p, "DELETE", "/rutas/" + ajena + "/publicacion").andExpect(status().isNotFound());
    }

    /** Quitar algo de la vista de los demás se puede siempre, aunque ya no se pueda publicar. */
    @Test
    void dejarDePublicarSePuedeSiempre() throws Exception {
        Piloto sinNormas = miembro(), suspendido = miembro(), seFue = miembro(), nunca = deFuera();
        for (Piloto p : List.of(sinNormas, suspendido, seFue)) publicarNueva(p, "Mía");
        jdbc.update("update usuarios set normas_aceptadas = 0 where id = ?", idDe(sinNormas));
        suspender(suspendido);
        jdbc.update("update usuarios set comunidad_desde = null where id = ?", idDe(seFue));
        rutaLarga(nunca, "Sin publicar", 0, 40);

        long ajena = rutaLarga(miembro(), "Ajena", 0, 40);
        for (Piloto p : List.of(sinNormas, suspendido, seFue, nunca)) {
            long ruta = jdbc.queryForObject("select id from ruta where usuario_id = ?", Long.class, idDe(p));
            pedir(p, "GET", "/rutas/" + ruta + "/publicacion").andExpect(status().isOk())
                    .andExpect(jsonPath("$.publicada").value(p != nunca));
            pedir(p, "PUT", "/rutas/" + ruta + "/publicacion", "{\"ensenarInclinacion\": true}").andExpect(status().isForbidden());
            pedir(p, "DELETE", "/rutas/" + ruta + "/publicacion").andExpect(status().isNoContent());
            assertThat(jdbc.queryForObject("select count(*) from publicacion where ruta_id = ?", Long.class, ruta)).isZero();
            pedir(p, "GET", "/rutas/" + ajena + "/publicacion").andExpect(status().isNotFound());
            pedir(p, "DELETE", "/rutas/" + ajena + "/publicacion").andExpect(status().isNotFound());
        }
    }

    @Test
    void laInclinacionSaleSoloSiSeEnseniaYCambiarlaNoMueveNada() throws Exception {
        Piloto p = miembro();
        long ruta = rutaLarga(p, "Curvas", 0, 40);
        long pub = publicar(p, ruta, true);
        pedir(p, "GET", "/publicaciones/" + pub).andExpect(jsonPath("$.inclinacionIzquierda").value(30.5)).andExpect(jsonPath("$.km").value(42));

        assertThat(publicar(p, ruta, false)).isEqualTo(pub);
        pedir(p, "GET", "/rutas/" + ruta + "/publicacion").andExpect(jsonPath("$.ensenarInclinacion").value(false));
        pedir(p, "GET", "/publicaciones/" + pub).andExpect(jsonPath("$.inclinacionIzquierda").isEmpty()).andExpect(jsonPath("$.inclinacionDerecha").isEmpty());
        pedir(p, "PUT", "/rutas/" + ruta + "/publicacion", "{}").andExpect(status().isBadRequest());
    }

    @Test
    void editarLaRutaCambiaLaPublicacion() throws Exception {
        Piloto p = miembro();
        long ruta = rutaLarga(p, "Antes", 0, 40);
        long pub = publicar(p, ruta, true);
        mockMvc.perform(put("/api/rutas/" + ruta).header("Authorization", bearer(p.token())).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\": \"Después\", \"descripcion\": \"Nueva\"}")).andExpect(status().isOk());
        pedir(p, "GET", "/publicaciones/" + pub).andExpect(jsonPath("$.nombre").value("Después")).andExpect(jsonPath("$.descripcion").value("Nueva"));
    }

    @Test
    void laListaDiceCualesEstanPublicadas() throws Exception {
        Piloto p = miembro();
        long publicada = rutaLarga(p, "Publicada", 0, 40), mia = rutaLarga(p, "Solo yo", 0, 40);
        publicar(p, publicada, true);
        publicarNueva(miembro(), "De otro");

        misRutas(p).andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[?(@.id == " + publicada + ")].publicada").value(true))
                .andExpect(jsonPath("$[?(@.id == " + mia + ")].publicada").value(false));
        editar(p, publicada, "Otro nombre").andExpect(jsonPath("$.publicada").value(true));
        editar(p, mia, "Otro nombre").andExpect(jsonPath("$.publicada").value(false));

        pedir(p, "DELETE", "/rutas/" + publicada + "/publicacion").andExpect(status().is2xxSuccessful());
        misRutas(p).andExpect(jsonPath("$[?(@.publicada == true)]", hasSize(0)));
    }

    @Test
    void laListaHaceLasMismasConsultasConUnaQueConVeinte() throws Exception {
        Piloto p = miembro();
        long conUna = 0;
        for (int i = 0; i < 20; i++) {
            long ruta = rutaLarga(p, "R" + i, 0, 25);
            jdbc.update("insert into foto_ruta (ruta_id, url, limpia) values (?, 'x', true)", ruta);
            publicar(p, ruta, true);
            if (i == 0) conUna = consultasDeMisRutas(p, 1);
        }
        assertThat(consultasDeMisRutas(p, 20)).isEqualTo(conUna);
    }

    private long consultasDeMisRutas(Piloto p, int esperadas) throws Exception {
        Statistics e = contarConsultas();
        misRutas(p).andExpect(jsonPath("$[?(@.publicada == true)]", hasSize(esperadas)));
        return e.getPrepareStatementCount();
    }

    private ResultActions misRutas(Piloto p) throws Exception {
        return mockMvc.perform(get("/api/rutas").header("Authorization", bearer(p.token()))).andExpect(status().isOk());
    }

    private ResultActions editar(Piloto p, long ruta, String nombre) throws Exception {
        return mockMvc.perform(put("/api/rutas/" + ruta).header("Authorization", bearer(p.token())).contentType(MediaType.APPLICATION_JSON)
                .content("{\"nombre\": \"%s\"}".formatted(nombre))).andExpect(status().isOk());
    }

    @Test
    void lasFotosAntiguasSeLimpianAntesDePublicar() throws Exception {
        Piloto p = miembro();
        long ruta = rutaLarga(p, "Fotos", 0, 40);
        jdbc.update("insert into foto_ruta (ruta_id, url) values (?, 'http://almacen/rutas/vieja.jpg')", ruta);
        when(almacen.esNuestra(anyString())).thenReturn(true);
        when(almacen.descargar("http://almacen/rutas/vieja.jpg")).thenReturn(LimpiaFotosTest.jpgConUbicacion(1));
        when(almacen.subir(any(byte[].class), eq("image/jpeg"), eq("rutas"))).thenReturn("http://almacen/rutas/nueva.jpg");

        long pub = publicar(p, ruta, true);

        pedir(p, "GET", "/publicaciones/" + pub).andExpect(jsonPath("$.fotos[0].url").value("http://almacen/rutas/nueva.jpg"));
        verify(almacen).borrar("http://almacen/rutas/vieja.jpg");
    }

    @Test
    void siUnaFotoNoSePuedeLimpiarNoSePublicaYDiceCual() throws Exception {
        Piloto p = miembro();
        long ruta = rutaLarga(p, "Fotos", 0, 40);
        jdbc.update("insert into foto_ruta (ruta_id, url) values (?, 'http://almacen/rutas/bien.jpg')", ruta);
        jdbc.update("insert into foto_ruta (ruta_id, url) values (?, 'http://almacen/rutas/mal.jpg')", ruta);
        when(almacen.esNuestra(anyString())).thenReturn(true);
        when(almacen.descargar("http://almacen/rutas/bien.jpg"))
                .thenReturn(com.jaime.trackifybackend.services.LimpiaFotos.limpiar(LimpiaFotosTest.jpgConUbicacion(1)));
        when(almacen.descargar("http://almacen/rutas/mal.jpg")).thenThrow(new IOException("no está"));

        String error = pedir(p, "PUT", "/rutas/" + ruta + "/publicacion", "{\"ensenarInclinacion\": true}")
                .andExpect(status().isBadRequest()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

        assertThat(error).isEqualTo("La foto 2 no se puede preparar. Quítala e inténtalo de nuevo.");
        pedir(p, "GET", "/rutas/" + ruta + "/publicacion").andExpect(jsonPath("$.publicada").value(false));
    }

    @Test
    void feedPorPaginasSoloDeQuienSigo() throws Exception {
        Piloto yo = miembro(), amigo = publico(), desconocido = publico();
        seguir(yo, amigo);
        publicarNueva(desconocido, "No la sigo");
        for (int i = 0; i < 20; i++) publicarNueva(amigo, "Amigo " + i);
        publicarNueva(yo, "Mía");

        String primera = leer(yo, "/feed");
        List<Integer> ids1 = JsonPath.read(primera, "$.publicaciones[*].id");
        String segunda = leer(yo, "/feed?antesDe=" + JsonPath.read(primera, "$.siguiente"));
        List<Integer> ids2 = JsonPath.read(segunda, "$.publicaciones[*].id");

        assertThat(ids1).hasSize(20).isSortedAccordingTo((a, b) -> b - a);
        assertThat((String) JsonPath.read(primera, "$.publicaciones[0].nombre")).isEqualTo("Mía");
        assertThat(ids2).hasSize(1);
        assertThat((Object) JsonPath.read(segunda, "$.siguiente")).isNull();
        assertThat(Stream.concat(ids1.stream(), ids2.stream()).distinct()).hasSize(21);

        pedir(yo, "DELETE", "/usuarios/" + amigo.nombre() + "/seguir").andExpect(status().isOk());
        pedir(yo, "GET", "/feed").andExpect(jsonPath("$.publicaciones", hasSize(1)));
    }

    @Test
    void elFeedHaceLasMismasConsultasConUnaQueConVeinte() throws Exception {
        Piloto yo = miembro();
        for (int i = 0; i < 20; i++) {
            Piloto amigo = publico();
            seguir(yo, amigo);
            long ruta = rutaLarga(amigo, "R" + i, 0, 25);
            String moto = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/motos")
                    .header("Authorization", bearer(amigo.token())).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"marca\": \"Honda\", \"modelo\": \"CB500\", \"apodo\": \"La Negra\"}"))
                    .andExpect(status().is2xxSuccessful()).andReturn().getResponse().getContentAsString();
            jdbc.update("update ruta set moto_id = ? where id = ?", ((Number) JsonPath.read(moto, "$.id")).longValue(), ruta);
            jdbc.update("insert into foto_ruta (ruta_id, url, limpia) values (?, 'x', true)", ruta);
            publicar(amigo, ruta, true);
            if (i == 0) {
                assertThat((String) JsonPath.read(leer(yo, "/feed"), "$.publicaciones[0].moto")).isEqualTo("Honda CB500");
                consultas(yo, 1);
            }
        }
        long conUna = consultas(yo, 1, "/feed?antesDe=" + (jdbc.queryForObject("select min(p.id) from publicacion p join seguimiento s on s.seguido_id = p.autor_id where s.seguidor_id = ?", Long.class, idDe(yo)) + 1));
        assertThat(consultas(yo, 20)).isEqualTo(conUna);
    }

    private long consultas(Piloto p, int esperadas) throws Exception {
        return consultas(p, esperadas, "/feed");
    }

    private long consultas(Piloto p, int esperadas, String ruta) throws Exception {
        Statistics e = contarConsultas();
        pedir(p, "GET", ruta).andExpect(jsonPath("$.publicaciones", hasSize(esperadas)));
        return e.getPrepareStatementCount();
    }

    private Statistics contarConsultas() {
        Statistics e = emf.unwrap(SessionFactory.class).getStatistics();
        e.setStatisticsEnabled(true);
        e.clear();
        return e;
    }

    @Test
    void meGustaDosVecesCuentaUno() throws Exception {
        Piloto autor = publico(), fan = miembro();
        long pub = publicarNueva(autor, "Buena");
        pedir(fan, "PUT", "/publicaciones/" + pub + "/me-gusta").andExpect(status().isNoContent());
        pedir(fan, "PUT", "/publicaciones/" + pub + "/me-gusta").andExpect(status().isNoContent());

        pedir(fan, "GET", "/publicaciones/" + pub).andExpect(jsonPath("$.meGusta").value(1)).andExpect(jsonPath("$.meGustaAMi").value(true));
        pedir(autor, "GET", "/publicaciones/" + pub).andExpect(jsonPath("$.meGustaAMi").value(false));
        pedir(autor, "GET", "/publicaciones/" + pub + "/me-gusta").andExpect(jsonPath("$[0].nombreUsuario").value(fan.nombre()));

        pedir(fan, "DELETE", "/publicaciones/" + pub + "/me-gusta").andExpect(status().isNoContent());
        pedir(fan, "GET", "/publicaciones/" + pub).andExpect(jsonPath("$.meGusta").value(0));
    }

    @Test
    void soloSalenFotosDePerfilNuestrasODeGoogle() throws Exception {
        // La app deja guardar cualquier enlace https: el de un servidor ajeno sabría la IP de quien mire el perfil
        Piloto p = publico(), otro = miembro();
        jdbc.update("update usuarios set fotourl = 'https://espia.com/a.jpg' where id = ?", idDe(p));
        pedir(otro, "GET", "/usuarios/" + p.nombre()).andExpect(jsonPath("$.fotoURL").isEmpty());
        jdbc.update("update usuarios set fotourl = 'https://espia.com/googleusercontent.com/a.jpg' where id = ?", idDe(p));
        pedir(otro, "GET", "/usuarios/" + p.nombre()).andExpect(jsonPath("$.fotoURL").isEmpty());
        jdbc.update("update usuarios set fotourl = 'https://lh3.googleusercontent.com/a/x' where id = ?", idDe(p));
        pedir(otro, "GET", "/usuarios/" + p.nombre()).andExpect(jsonPath("$.fotoURL").value("https://lh3.googleusercontent.com/a/x"));
    }

    @Test
    void nadaPrivadoSeEscapa() throws Exception {
        Piloto autor = publico(), otro = miembro();
        sitio(autor, CASA, 1500);
        long ruta = rutaLarga(autor, "Secreta", 0, 100);
        jdbc.update("update ruta set clave_subida = 'clave-de-prueba' where id = ?", ruta);
        long pub = publicar(autor, ruta, true);
        seguir(otro, autor);
        seguir(autor, publico());
        pedir(autor, "PUT", "/publicaciones/" + pub + "/me-gusta");

        String u = "/usuarios/" + autor.nombre();
        for (String llamada : new String[]{"", "/feed", "/publicaciones/" + pub, "/usuarios?buscar=" + autor.nombre(), u, u + "/publicaciones",
                u + "/seguidores", u + "/seguidos", "/solicitudes", "/bloqueados", "/sitios-ocultos"}) {
            String json = leer(otro, llamada);
            assertThat(json).as(llamada).doesNotContain("187", "4321", "5432", "13:37", "14:49", autor.email(), "33.3", "MOVIL", "42.4", "clave-de-prueba");
            assertThat(json.toLowerCase()).as(llamada).doesNotContain("velocidad", "duracion", "hora", "email", "serie", "desvio", "contrasenia", "clave");
        }
        for (Double latitud : latitudes(trazada(otro, pub))) assertThat(latitud).isGreaterThan(CASA + 0.009);

        // Y las llamadas de siempre siguen siendo solo del dueño
        for (String privada : new String[]{"/puntos", "/fotos"}) {
            mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/rutas/" + ruta + privada)
                    .header("Authorization", bearer(otro.token()))).andExpect(status().is4xxClientError());
        }
    }

    /** Limpiar las fotos tarda: mientras, puede haber salido desde otro móvil y sus sitios ocultos ya no están. */
    @Test
    void salirMientrasSePublicaNoDejaLaRutaPublicada() throws Exception {
        Piloto p = miembro();
        long ruta = rutaLarga(p, "Lenta", 0, 40);
        jdbc.update("insert into foto_ruta (ruta_id, url) values (?, 'http://almacen/rutas/lenta.jpg')", ruta);
        when(almacen.esNuestra(anyString())).thenReturn(true);
        when(almacen.descargar("http://almacen/rutas/lenta.jpg")).thenAnswer(i -> {
            pedir(p, "DELETE", "/salir").andExpect(status().is2xxSuccessful());
            return com.jaime.trackifybackend.services.LimpiaFotos.limpiar(LimpiaFotosTest.jpgConUbicacion(1));
        });
        pedir(p, "PUT", "/rutas/" + ruta + "/publicacion", "{\"ensenarInclinacion\": true}").andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select count(*) from publicacion where ruta_id = ?", Integer.class, ruta)).isZero();
    }
}

package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.models.FotoRuta;
import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.repositories.FotoRutaRepository;
import com.jaime.trackifybackend.repositories.RutaRepository;
import com.jaime.trackifybackend.services.ISubirArchivosService;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Fotos de las rutas con su copia pequeña: subir, listar sin una consulta por ruta y borrar las dos. */
class FotosRutaTest extends ApiTestBase {

    private static final String GRANDE = "http://almacen/rutas/a.jpg", MINI = "http://almacen/rutas/mini/a.jpg";

    @MockitoBean private ISubirArchivosService almacen;
    @Autowired private RutaRepository rutaRepository;
    @Autowired private FotoRutaRepository fotoRutaRepository;
    @Autowired private EntityManagerFactory emf;

    @BeforeEach
    void almacenDePega() throws IOException {
        when(almacen.subir(any(), eq("rutas"))).thenReturn(GRANDE);
        when(almacen.subir(any(byte[].class), eq("image/jpeg"), eq("rutas/mini"))).thenReturn(MINI);
    }

    @Test
    void alSubirUnaFotoElListadoTraeSuMiniatura() throws Exception {
        String token = registrarNuevo();
        long id = guardarRuta(token, "Con foto");

        subir(token, id, jpg());

        mockMvc.perform(get("/api/rutas").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fotos", hasSize(1)))
                .andExpect(jsonPath("$[0].fotos[0].url").value(GRANDE))
                .andExpect(jsonPath("$[0].fotos[0].miniatura").value(MINI));
    }

    @Test
    void siNoSePuedeHacerLaMiniaturaSeGuardaLaFotoYSeUsaLaOriginal() throws Exception {
        String token = registrarNuevo();
        long ilegible = guardarRuta(token, "Ilegible");
        subir(token, ilegible, new byte[]{1, 2, 3});

        when(almacen.subir(any(byte[].class), anyString(), anyString())).thenThrow(new IOException("sin red"));
        long sinRed = guardarRuta(token, "Sin red");
        subir(token, sinRed, jpg());

        for (long id : new long[]{ilegible, sinRed}) {
            mockMvc.perform(get("/api/rutas/" + id + "/fotos").header("Authorization", bearer(token)))
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].miniatura").value(GRANDE));
        }
    }

    @Test
    void alBorrarLaFotoLaRutaOLaCuentaSeBorranLasDosCopias() throws Exception {
        String token = registrarNuevo();

        long id = guardarRuta(token, "Foto");
        conFoto(id, "foto");
        long fotoId = fotoRutaRepository.findByRutaOrderByIdAsc(rutaRepository.findById(id).orElseThrow()).getFirst().getId();
        mockMvc.perform(delete("/api/rutas/" + id + "/fotos/" + fotoId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        borradas("foto");

        conFoto(id, "ruta");
        mockMvc.perform(delete("/api/rutas/" + id).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        borradas("ruta");

        conFoto(guardarRuta(token, "Cuenta"), "cuenta");
        mockMvc.perform(delete("/api/usuario").header("Authorization", bearer(token)))
                .andExpect(status().is2xxSuccessful());
        borradas("cuenta");
    }

    @Test
    void elListadoHaceLasMismasConsultasConUnaRutaQueConSeis() throws Exception {
        String token = registrarNuevo();
        conFoto(guardarRuta(token, "Una"), "una");
        long conUna = consultasDelListado(token, 1);

        for (int i = 0; i < 5; i++) {
            long id = guardarRuta(token, "Otra " + i);
            conFoto(id, "x" + i);
            conFoto(id, "y" + i);
        }

        assertThat(consultasDelListado(token, 6)).isEqualTo(conUna);
    }

    private long consultasDelListado(String token, int rutas) throws Exception {
        Statistics estadisticas = emf.unwrap(SessionFactory.class).getStatistics();
        estadisticas.setStatisticsEnabled(true);
        estadisticas.clear();
        mockMvc.perform(get("/api/rutas").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$", hasSize(rutas)));
        return estadisticas.getPrepareStatementCount();
    }

    private void subir(String token, long id, byte[] datos) throws Exception {
        mockMvc.perform(multipart("/api/rutas/" + id + "/fotos")
                        .file(new MockMultipartFile("foto", "foto.jpg", "image/jpeg", datos))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());
    }

    private void conFoto(long rutaId, String nombre) {
        Ruta ruta = rutaRepository.findById(rutaId).orElseThrow();
        FotoRuta foto = new FotoRuta();
        foto.setRuta(ruta);
        foto.setUrl(nombre + ".jpg");
        foto.setMiniUrl(nombre + "-mini.jpg");
        fotoRutaRepository.save(foto);
    }

    private void borradas(String nombre) {
        verify(almacen).borrar(nombre + ".jpg");
        verify(almacen).borrar(nombre + "-mini.jpg");
    }

    private static byte[] jpg() throws IOException {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(900, 600, BufferedImage.TYPE_INT_RGB), "jpg", salida);
        return salida.toByteArray();
    }
}

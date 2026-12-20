package com.jaime.trackifybackend.services;

import com.jaime.trackifybackend.DTO.NuevaRutaDTO.PuntoDTO;
import com.jaime.trackifybackend.models.Datos;
import com.jaime.trackifybackend.models.Lado;
import com.jaime.trackifybackend.models.Origen;
import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.DatosRepository;
import com.jaime.trackifybackend.repositories.RutaRepository;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Guardar la ruta con los puntos por lotes: todos, en orden, y o todo o nada. */
@SpringBootTest
class RutaServiceTest {

    @Autowired private RutaService rutaService;
    @Autowired private RutaRepository rutaRepository;
    @Autowired private DatosRepository datosRepository;
    @Autowired private UsuarioRepository usuarioRepository;

    @Test
    void guardaTodosLosPuntosEnOrdenAunqueSeanVariosLotes() {
        Ruta guardada = rutaService.guardar(ruta(), puntos(1234));

        List<Datos> leidos = datosRepository.findByRutaOrderByIdAsc(guardada);
        assertThat(leidos).extracting(Datos::getVelocidad)
                .containsExactlyElementsOf(IntStream.range(0, 1234).mapToObj(i -> (double) i).toList());
        assertThat(leidos.get(1)).satisfies(d -> {
            assertThat(d.getLatitud()).isEqualTo(37.5);
            assertThat(d.getLongitud()).isEqualTo(-6.9);
            assertThat(d.getInclinacion()).isEqualTo(12.5);
            assertThat(d.getHora()).isEqualTo(LocalTime.of(10, 0, 1));
        });
    }

    @Test
    void siFallaAMitadNoQuedaNiLaRutaNiLosPuntos() {
        List<PuntoDTO> puntos = puntos(700);
        puntos.set(600, null); // revienta en el segundo lote, con el primero ya insertado
        long rutasAntes = rutaRepository.count(), puntosAntes = datosRepository.count();

        assertThatThrownBy(() -> rutaService.guardar(ruta(), puntos)).isInstanceOf(NullPointerException.class);

        assertThat(rutaRepository.count()).isEqualTo(rutasAntes);
        assertThat(datosRepository.count()).isEqualTo(puntosAntes);
    }

    @Test
    void guardaElLadoDeCadaPuntoYLaTrazada() {
        List<PuntoDTO> puntos = puntos(3);
        puntos.get(0).setLado(Lado.IZQUIERDA);
        puntos.get(1).setLado(Lado.DERECHA); // el tercero, sin lado: versiones antiguas de la app

        Ruta guardada = rutaService.guardar(ruta(), puntos);

        assertThat(datosRepository.findByRutaOrderByIdAsc(guardada)).extracting(Datos::getLado)
                .containsExactly(Lado.IZQUIERDA, Lado.DERECHA, null);
        assertThat(rutaRepository.findById(guardada.getId()).orElseThrow().getTrazada().split(";")).hasSize(3);
    }

    @Test
    void lasRutasAntiguasRecibenSuTrazadaAlArrancar() {
        Ruta guardada = rutaService.guardar(ruta(), puntos(3));
        String trazada = guardada.getTrazada();
        guardada.setTrazada(null);
        rutaRepository.saveAndFlush(guardada);

        rutaService.completarTrazadas();

        assertThat(rutaRepository.findById(guardada.getId()).orElseThrow().getTrazada()).isEqualTo(trazada);
    }

    private Ruta ruta() {
        Usuario u = new Usuario();
        u.setNombre("Piloto");
        u.setEmail("lotes-" + UUID.randomUUID() + "@test.com");
        u.setContrasenia("secreta123");
        Ruta ruta = new Ruta();
        ruta.setNombre("Larga");
        ruta.setOrigen(Origen.MOVIL);
        ruta.setUsuario(usuarioRepository.save(u));
        return ruta;
    }

    private static List<PuntoDTO> puntos(int cuantos) {
        List<PuntoDTO> lista = new ArrayList<>();
        for (int i = 0; i < cuantos; i++) {
            PuntoDTO p = new PuntoDTO();
            p.setLatitud(37.5);
            p.setLongitud(-6.9);
            p.setVelocidad(i);
            p.setInclinacion(12.5);
            p.setHora(LocalTime.of(10, 0).plusSeconds(i));
            lista.add(p);
        }
        return lista;
    }
}

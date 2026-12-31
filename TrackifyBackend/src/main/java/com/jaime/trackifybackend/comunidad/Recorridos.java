package com.jaime.trackifybackend.comunidad;

import com.jaime.trackifybackend.comunidad.RecorteRuta.Zona;
import com.jaime.trackifybackend.comunidad.modelos.SitioOculto;
import com.jaime.trackifybackend.comunidad.repositorios.SitioOcultoRepository;
import com.jaime.trackifybackend.services.Trazada.Punto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Stream;

/** El recorrido recortado de las rutas de alguien, según sus sitios ocultos. */
@Component
class Recorridos {

    private static final double METROS_POR_GRADO = 111_195;

    private final SitioOcultoRepository sitios;
    private final DesvioPuntas desvios;
    private final JdbcTemplate jdbc;

    Recorridos(SitioOcultoRepository sitios, DesvioPuntas desvios, JdbcTemplate jdbc) {
        this.sitios = sitios;
        this.desvios = desvios;
        this.jdbc = jdbc;
    }

    /** Para lo que se publica ahora: los sitios que tiene, como los tiene. */
    List<Zona> zonasParaPublicar(Long usuarioId) {
        return sitios.findByUsuarioIdAndBorradoFalseOrderById(usuarioId).stream().map(Recorridos::actual).toList();
    }

    /**
     * Para lo ya publicado: también los quitados y lo que ocultaban antes de reducirlos. Un sitio nunca se destapa, pero
     * si cubre una punta le quita su círculo (ver RecorteRuta) y puede verse algo que ese círculo tapaba, lejos de ella.
     */
    List<Zona> zonasParaRecalcular(Long usuarioId) {
        return sitios.findByUsuarioIdOrderById(usuarioId).stream().flatMap(s -> Stream.of(actual(s), maxima(s))).toList();
    }

    void recalcular(Long usuarioId) {
        List<Zona> zonas = zonasParaRecalcular(usuarioId);
        for (Long rutaId : jdbc.queryForList("select ruta_id from publicacion where autor_id = ?", Long.class, usuarioId)) {
            jdbc.update("update publicacion set trazada = ? where ruta_id = ?", recortar(usuarioId, puntos(rutaId), zonas), rutaId);
        }
    }

    /** Lo que ven los demás de una ruta suya. */
    String recortar(Long usuarioId, List<Punto> puntos, List<Zona> zonas) {
        return RecorteRuta.de(puntos, zonas, p -> desvios.circulo(usuarioId, p));
    }

    List<Punto> puntos(Long rutaId) {
        return jdbc.query("select latitud, longitud from datos where ruta_id = ? order by id",
                (rs, i) -> new Punto(rs.getDouble(1), rs.getDouble(2), 0), rutaId);
    }

    static Zona actual(SitioOculto s) {
        return zona(s, s.getDistanciaM(), s.getDesvioNorte(), s.getDesvioEste());
    }

    private static Zona maxima(SitioOculto s) {
        return zona(s, s.getDistanciaMaximaM(), s.getDesvioMaximaNorte(), s.getDesvioMaximaEste());
    }

    private static Zona zona(SitioOculto s, int metros, double norte, double este) {
        double latitud = s.getLatitud() + norte * metros / METROS_POR_GRADO;
        double longitud = s.getLongitud() + este * metros / (METROS_POR_GRADO * Math.max(0.01, Math.cos(Math.toRadians(s.getLatitud()))));
        return new Zona(latitud, longitud, metros / 1000.0);
    }
}

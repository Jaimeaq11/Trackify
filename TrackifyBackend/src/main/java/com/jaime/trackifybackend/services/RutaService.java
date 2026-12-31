package com.jaime.trackifybackend.services;

import com.jaime.trackifybackend.DTO.NuevaRutaDTO.PuntoDTO;
import com.jaime.trackifybackend.comunidad.BorradosComunidad;
import com.jaime.trackifybackend.models.FotoRuta;
import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.repositories.FotoRutaRepository;
import com.jaime.trackifybackend.repositories.RutaRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.sql.Types;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/** Operaciones sobre rutas que comparten la API, la web y el panel de admin (borrar, fotos). */
@Service
public class RutaService {

    private static final int PUNTOS_POR_LOTE = 500;
    private static final String INSERTAR_PUNTO =
            "insert into datos (ruta_id, latitud, longitud, velocidad, inclinacion, lado, hora, satelites, hdop) values (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private final RutaRepository rutaRepository;
    private final FotoRutaRepository fotoRutaRepository;
    private final ISubirArchivosService almacen;
    private final JdbcTemplate jdbc;
    private final BorradosComunidad comunidad;

    public RutaService(RutaRepository rutaRepository, FotoRutaRepository fotoRutaRepository,
                       ISubirArchivosService almacen, JdbcTemplate jdbc, BorradosComunidad comunidad) {
        this.rutaRepository = rutaRepository;
        this.fotoRutaRepository = fotoRutaRepository;
        this.almacen = almacen;
        this.jdbc = jdbc;
        this.comunidad = comunidad;
    }

    /**
     * Guarda la ruta con sus puntos: o todo o nada. Los puntos van en lotes con JDBC porque Hibernate,
     * con ids autogenerados, los inserta de uno en uno (un viaje a la base de datos por punto).
     */
    @Transactional
    public Ruta guardar(Ruta ruta, List<PuntoDTO> puntos) {
        Ruta guardada = rutaRepository.saveAndFlush(ruta);
        jdbc.batchUpdate(INSERTAR_PUNTO, puntos, PUNTOS_POR_LOTE, (ps, punto) -> {
            ps.setLong(1, guardada.getId());
            ps.setDouble(2, punto.getLatitud());
            ps.setDouble(3, punto.getLongitud());
            ps.setDouble(4, punto.getVelocidad());
            ps.setDouble(5, punto.getInclinacion());
            ps.setString(6, punto.getLado() == null ? null : punto.getLado().name());
            ps.setObject(7, punto.getHora(), Types.TIME);
            ps.setObject(8, punto.getSatelites(), Types.INTEGER);
            ps.setObject(9, punto.getHdop(), Types.DOUBLE);
        });
        guardada.setTrazada(Trazada.de(puntos.stream()
                .map(p -> new Trazada.Punto(p.getLatitud(), p.getLongitud(), p.getInclinacion()))
                .toList()));
        return guardada;
    }

    /** Al arrancar, las rutas de antes de existir la trazada se quedan con la suya (solo la primera vez). */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void completarTrazadas() {
        for (Long id : jdbc.queryForList("select id from ruta where trazada is null", Long.class)) {
            List<Trazada.Punto> puntos = jdbc.query(
                    "select latitud, longitud, inclinacion from datos where ruta_id = ? order by id",
                    (rs, i) -> new Trazada.Punto(rs.getDouble(1), rs.getDouble(2), rs.getDouble(3)), id);
            jdbc.update("update ruta set trazada = ? where id = ?", Trazada.de(puntos), id);
        }
    }

    /** Borra la ruta con sus puntos, su publicación y sus fotos (también del almacén). */
    @Transactional
    public void borrar(Ruta ruta) {
        List<String> urls = urls(fotoRutaRepository.findByRutaOrderByIdAsc(ruta));
        comunidad.deRuta(ruta.getId(), ruta.getUsuario().getId());
        rutaRepository.delete(ruta);
        rutaRepository.flush();
        urls.forEach(almacen::borrar);
    }

    public List<FotoRuta> fotos(Ruta ruta) {
        return fotoRutaRepository.findByRutaOrderByIdAsc(ruta);
    }

    @Transactional
    public FotoRuta anadirFoto(Ruta ruta, MultipartFile foto) throws IOException {
        if (fotoRutaRepository.countByRuta(ruta) >= FotoRuta.MAX_POR_RUTA) {
            throw ErrorUsuario.datos("Como mucho " + FotoRuta.MAX_POR_RUTA + " fotos por ruta");
        }
        String error = ISubirArchivosService.errorImagen(foto);
        if (error != null) throw ErrorUsuario.datos(error);

        FotoRuta f = new FotoRuta();
        f.setRuta(ruta);
        f.setUrl(almacen.subir(foto, "rutas"));
        f.setLimpia(true); // el almacén las limpia al subirlas
        f.setMiniUrl(subirMiniatura(foto.getBytes()));
        return fotoRutaRepository.save(f);
    }

    /** Sin miniatura se enseña la original, así que un fallo aquí no impide guardar la foto. */
    private String subirMiniatura(byte[] foto) {
        byte[] mini = Miniatura.crear(foto);
        if (mini == null) return null;
        try {
            return almacen.subir(mini, "image/jpeg", "rutas/mini");
        } catch (IOException e) {
            return null;
        }
    }

    /** Todo lo que hay en el almacén de esas fotos: la original y, si tiene, su miniatura. */
    static List<String> urls(List<FotoRuta> fotos) {
        return fotos.stream()
                .flatMap(f -> Stream.of(f.getUrl(), f.getMiniUrl()))
                .filter(Objects::nonNull)
                .toList();
    }

    @Transactional
    public void borrarFoto(Ruta ruta, Long fotoId) {
        FotoRuta f = fotoRutaRepository.findById(fotoId)
                .filter(x -> x.getRuta().getId().equals(ruta.getId()))
                .orElseThrow(() -> ErrorUsuario.noEncontrado("Foto no encontrada"));
        fotoRutaRepository.delete(f);
        urls(List.of(f)).forEach(almacen::borrar);
    }
}

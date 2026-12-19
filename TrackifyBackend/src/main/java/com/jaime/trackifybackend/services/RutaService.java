package com.jaime.trackifybackend.services;

import com.jaime.trackifybackend.DTO.NuevaRutaDTO.PuntoDTO;
import com.jaime.trackifybackend.models.FotoRuta;
import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.repositories.FotoRutaRepository;
import com.jaime.trackifybackend.repositories.RutaRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.sql.Types;
import java.util.List;

/** Operaciones sobre rutas que comparten la API, la web y el panel de admin (borrar, fotos). */
@Service
public class RutaService {

    private static final int PUNTOS_POR_LOTE = 500;
    private static final String INSERTAR_PUNTO =
            "insert into datos (ruta_id, latitud, longitud, velocidad, inclinacion, hora) values (?, ?, ?, ?, ?, ?)";

    private final RutaRepository rutaRepository;
    private final FotoRutaRepository fotoRutaRepository;
    private final ISubirArchivosService almacen;
    private final JdbcTemplate jdbc;

    public RutaService(RutaRepository rutaRepository, FotoRutaRepository fotoRutaRepository,
                       ISubirArchivosService almacen, JdbcTemplate jdbc) {
        this.rutaRepository = rutaRepository;
        this.fotoRutaRepository = fotoRutaRepository;
        this.almacen = almacen;
        this.jdbc = jdbc;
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
            ps.setObject(6, punto.getHora(), Types.TIME);
        });
        return guardada;
    }

    /** Borra la ruta con sus puntos y sus fotos (también del almacén). */
    @Transactional
    public void borrar(Ruta ruta) {
        List<String> urls = fotoRutaRepository.findByRutaOrderByIdAsc(ruta).stream().map(FotoRuta::getUrl).toList();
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
        return fotoRutaRepository.save(f);
    }

    @Transactional
    public void borrarFoto(Ruta ruta, Long fotoId) {
        FotoRuta f = fotoRutaRepository.findById(fotoId)
                .filter(x -> x.getRuta().getId().equals(ruta.getId()))
                .orElseThrow(() -> ErrorUsuario.noEncontrado("Foto no encontrada"));
        fotoRutaRepository.delete(f);
        almacen.borrar(f.getUrl());
    }
}

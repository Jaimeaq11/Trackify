package com.jaime.trackifybackend.services;

import com.jaime.trackifybackend.models.FotoRuta;
import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.repositories.FotoRutaRepository;
import com.jaime.trackifybackend.repositories.RutaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/** Operaciones sobre rutas que comparten la API, la web y el panel de admin (borrar, fotos). */
@Service
public class RutaService {

    private final RutaRepository rutaRepository;
    private final FotoRutaRepository fotoRutaRepository;
    private final ISubirArchivosService almacen;

    public RutaService(RutaRepository rutaRepository, FotoRutaRepository fotoRutaRepository,
                       ISubirArchivosService almacen) {
        this.rutaRepository = rutaRepository;
        this.fotoRutaRepository = fotoRutaRepository;
        this.almacen = almacen;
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

package com.jaime.trackifybackend.services;

import com.jaime.trackifybackend.DTO.Estadisticas;
import com.jaime.trackifybackend.DTO.MotoDTO;
import com.jaime.trackifybackend.models.Moto;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.DispositivoRepository;
import com.jaime.trackifybackend.repositories.MotoRepository;
import com.jaime.trackifybackend.repositories.RutaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Year;
import java.util.List;

/** Garaje del piloto: sus motos, con su foto y sus estadísticas. Lo usan la API y la web. */
@Service
public class MotoService {

    public static final int MAX_MOTOS = 20;

    private final MotoRepository motoRepository;
    private final RutaRepository rutaRepository;
    private final DispositivoRepository dispositivoRepository;
    private final ISubirArchivosService almacen;

    public MotoService(MotoRepository motoRepository, RutaRepository rutaRepository,
                       DispositivoRepository dispositivoRepository, ISubirArchivosService almacen) {
        this.motoRepository = motoRepository;
        this.rutaRepository = rutaRepository;
        this.dispositivoRepository = dispositivoRepository;
        this.almacen = almacen;
    }

    public List<Moto> deUsuario(Usuario usuario) {
        return motoRepository.findByUsuarioOrderByIdAsc(usuario);
    }

    /** La moto si es del usuario; si no, 404 (no decimos si existe). */
    public Moto deUsuario(Long id, Usuario usuario) {
        return motoRepository.findByIdAndUsuario(id, usuario)
                .orElseThrow(() -> ErrorUsuario.noEncontrado("Moto no encontrada"));
    }

    @Transactional
    public Moto crear(Usuario usuario, MotoDTO dto) {
        if (deUsuario(usuario).size() >= MAX_MOTOS) {
            throw ErrorUsuario.datos("Como mucho puedes tener " + MAX_MOTOS + " motos");
        }
        Moto moto = new Moto();
        moto.setUsuario(usuario);
        aplicar(moto, dto);
        return motoRepository.save(moto);
    }

    @Transactional
    public Moto editar(Moto moto, MotoDTO dto) {
        aplicar(moto, dto);
        return motoRepository.save(moto);
    }

    /** Borra la moto. Sus rutas se quedan (sin moto) y su dispositivo sigue siendo del piloto, pero sin moto. */
    @Transactional
    public void borrar(Moto moto) {
        rutaRepository.quitarMoto(moto);
        dispositivoRepository.findByMoto(moto).ifPresent(d -> {
            d.setMoto(null);
            dispositivoRepository.saveAndFlush(d);
        });
        String foto = moto.getFotoURL();
        motoRepository.delete(moto);
        almacen.borrar(foto);
    }

    @Transactional
    public Moto ponerFoto(Moto moto, MultipartFile foto) throws IOException {
        String error = ISubirArchivosService.errorImagen(foto);
        if (error != null) throw ErrorUsuario.datos(error);
        String url = almacen.subir(foto, "motos");
        almacen.borrar(moto.getFotoURL());
        moto.setFotoURL(url);
        return motoRepository.save(moto);
    }

    @Transactional
    public Moto quitarFoto(Moto moto) {
        almacen.borrar(moto.getFotoURL());
        moto.setFotoURL(null);
        return motoRepository.save(moto);
    }

    public Estadisticas estadisticas(Moto moto) {
        return Estadisticas.de(rutaRepository.findByMotoOrderByFechaDescHoraInicioDesc(moto));
    }

    private void aplicar(Moto moto, MotoDTO dto) {
        String marca = limpio(dto.getMarca());
        String modelo = limpio(dto.getModelo());
        String apodo = limpio(dto.getApodo());
        String color = limpio(dto.getColor());
        int anioMax = Year.now().getValue() + 1;

        if (marca.isEmpty()) throw ErrorUsuario.datos("Escribe la marca");
        if (modelo.isEmpty()) throw ErrorUsuario.datos("Escribe el modelo");
        if (marca.length() > 40 || modelo.length() > 40) throw ErrorUsuario.datos("Marca y modelo: máximo 40 caracteres");
        if (apodo.length() > 30) throw ErrorUsuario.datos("El apodo no puede pasar de 30 caracteres");
        if (color.length() > 30) throw ErrorUsuario.datos("El color no puede pasar de 30 caracteres");
        if (dto.getAnio() != null && (dto.getAnio() < 1900 || dto.getAnio() > anioMax)) {
            throw ErrorUsuario.datos("El año tiene que estar entre 1900 y " + anioMax);
        }
        if (dto.getCilindrada() != null && (dto.getCilindrada() < 0 || dto.getCilindrada() > 3000)) {
            throw ErrorUsuario.datos("La cilindrada tiene que estar entre 0 y 3000 cc");
        }
        if (dto.getPotencia() != null && (dto.getPotencia() < 0 || dto.getPotencia() > 500)) {
            throw ErrorUsuario.datos("La potencia tiene que estar entre 0 y 500 CV");
        }

        moto.setMarca(marca);
        moto.setModelo(modelo);
        moto.setApodo(apodo.isEmpty() ? null : apodo);
        moto.setColor(color.isEmpty() ? null : color);
        moto.setAnio(dto.getAnio());
        moto.setCilindrada(dto.getCilindrada() == null ? 0 : dto.getCilindrada());
        moto.setPotencia(dto.getPotencia() == null ? 0 : dto.getPotencia());
    }

    private static String limpio(String s) {
        return s == null ? "" : s.trim();
    }
}

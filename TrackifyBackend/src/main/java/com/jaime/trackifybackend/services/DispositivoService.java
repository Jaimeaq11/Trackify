package com.jaime.trackifybackend.services;

import com.jaime.trackifybackend.models.Dispositivo;
import com.jaime.trackifybackend.models.Moto;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.DispositivoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Dispositivos Trackify:
 *  - un admin los da de alta con la serie y el PIN que saca el ESP32 por el Monitor Serie;
 *  - el piloto los vincula a una moto metiendo ese PIN (el mismo del emparejamiento Bluetooth);
 *  - mientras tengan dueño, nadie más puede vincularlos.
 */
@Service
public class DispositivoService {

    private final DispositivoRepository dispositivoRepository;
    private final PasswordEncoder passwordEncoder;

    public DispositivoService(DispositivoRepository dispositivoRepository, PasswordEncoder passwordEncoder) {
        this.dispositivoRepository = dispositivoRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<Dispositivo> deUsuario(Usuario usuario) {
        return dispositivoRepository.findByUsuarioOrderBySerieAsc(usuario);
    }

    // ---------- Piloto ----------

    @Transactional
    public Dispositivo vincular(Usuario usuario, String serieEscrita, String pin, Moto moto) {
        String serie = Dispositivo.normalizarSerie(serieEscrita);
        Dispositivo d = dispositivoRepository.findBySerie(serie)
                .orElseThrow(() -> ErrorUsuario.noEncontrado("No conocemos ese dispositivo. Revisa el nombre (Trackify-XXXXXX)."));

        if (pin == null || !passwordEncoder.matches(pin.trim(), d.getPinHash())) {
            throw new ErrorUsuario(HttpStatus.FORBIDDEN, "PIN incorrecto");
        }
        if (d.getUsuario() != null && !d.getUsuario().getId().equals(usuario.getId())) {
            throw new ErrorUsuario(HttpStatus.CONFLICT, "Este dispositivo ya está vinculado a otra cuenta");
        }
        if (!moto.getUsuario().getId().equals(usuario.getId())) {
            throw ErrorUsuario.noEncontrado("Moto no encontrada");
        }

        // Un dispositivo por moto: si la moto ya llevaba otro, ese se queda sin moto (pero sigue siendo tuyo)
        dispositivoRepository.findByMoto(moto)
                .filter(otro -> !otro.getId().equals(d.getId()))
                .ifPresent(otro -> {
                    otro.setMoto(null);
                    dispositivoRepository.saveAndFlush(otro);
                });

        d.setUsuario(usuario);
        d.setMoto(moto);
        d.setFechaVinculacion(LocalDateTime.now());
        return dispositivoRepository.save(d);
    }

    /** El piloto deja el dispositivo libre (por ejemplo, si vende la moto). */
    @Transactional
    public void desvincular(Usuario usuario, String serieEscrita) {
        Dispositivo d = dispositivoRepository.findBySerie(Dispositivo.normalizarSerie(serieEscrita))
                .filter(x -> x.getUsuario() != null && x.getUsuario().getId().equals(usuario.getId()))
                .orElseThrow(() -> ErrorUsuario.noEncontrado("No tienes ningún dispositivo con ese nombre"));
        liberar(d);
    }

    // ---------- Admin ----------

    public List<Dispositivo> todos() {
        return dispositivoRepository.findAllByOrderByFechaAltaDesc();
    }

    public Dispositivo porId(Long id) {
        return dispositivoRepository.findById(id).orElseThrow(() -> ErrorUsuario.noEncontrado("Dispositivo no encontrado"));
    }

    @Transactional
    public Dispositivo alta(String serieEscrita, String pin, String notas) {
        String serie = Dispositivo.normalizarSerie(serieEscrita);
        if (!serie.matches("[0-9A-F]{6}")) {
            throw ErrorUsuario.datos("La serie son 6 caracteres hexadecimales (ej. A1B2C3), como sale en el Monitor Serie");
        }
        if (dispositivoRepository.existsBySerie(serie)) throw ErrorUsuario.datos("Ese dispositivo ya está dado de alta");
        Dispositivo d = new Dispositivo();
        d.setSerie(serie);
        d.setPinHash(cifrarPin(pin));
        d.setNotas(notas == null || notas.isBlank() ? null : notas.trim());
        return dispositivoRepository.save(d);
    }

    /** Tras resetear el ESP32 (BOOT 10 s) sale un PIN nuevo: el admin lo apunta aquí. */
    @Transactional
    public void cambiarPin(Dispositivo d, String pin) {
        d.setPinHash(cifrarPin(pin));
        dispositivoRepository.save(d);
    }

    @Transactional
    public void liberar(Dispositivo d) {
        d.setUsuario(null);
        d.setMoto(null);
        d.setFechaVinculacion(null);
        dispositivoRepository.save(d);
    }

    @Transactional
    public void borrar(Dispositivo d) {
        dispositivoRepository.delete(d);
    }

    private String cifrarPin(String pin) {
        String limpio = pin == null ? "" : pin.trim();
        if (!limpio.matches("\\d{6}")) throw ErrorUsuario.datos("El PIN son 6 números");
        return passwordEncoder.encode(limpio);
    }
}

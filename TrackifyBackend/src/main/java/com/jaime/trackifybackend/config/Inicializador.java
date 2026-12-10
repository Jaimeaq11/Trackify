package com.jaime.trackifybackend.config;

import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Al arrancar se asegura de que haya al menos un administrador:
 *  - si la cuenta ADMIN_EMAIL existe, la asciende a admin;
 *  - si no existe, la crea con la contraseña CONTRASENIA_ADMIN.
 * Si ya hay algún admin no toca nada (los demás se gestionan desde /admin).
 */
@Component
public class Inicializador {

    private static final Logger log = LoggerFactory.getLogger(Inicializador.class);

    private final DetallesUsuarioService usuarioService;
    private final UsuarioRepository usuarioRepository;
    private final String emailAdmin;
    private final String contraseniaAdmin;

    public Inicializador(DetallesUsuarioService usuarioService, UsuarioRepository usuarioRepository,
                         @Value("${app.admin.email}") String emailAdmin,
                         @Value("${CONTRASENIA_ADMIN:}") String contraseniaAdmin) {
        this.usuarioService = usuarioService;
        this.usuarioRepository = usuarioRepository;
        this.emailAdmin = emailAdmin.trim();
        this.contraseniaAdmin = contraseniaAdmin;
    }

    @PostConstruct
    public void inicializarDatos() {
        if (usuarioRepository.countByRolIgnoreCase("admin") > 0) return;

        Usuario existente = usuarioService.buscarUsuarioPorEmail(emailAdmin);
        if (existente != null) {
            existente.setRol("admin");
            existente.setBloqueado(false);
            usuarioService.actualizar(existente);
            log.info("Cuenta {} ascendida a administrador (no había ninguno).", emailAdmin);
            return;
        }
        if (contraseniaAdmin.isBlank()) {
            log.warn("No hay ningún administrador y falta CONTRASENIA_ADMIN para crear {}.", emailAdmin);
            return;
        }
        Usuario admin = new Usuario();
        admin.setNombre("Admin");
        admin.setEmail(emailAdmin);
        admin.setContrasenia(contraseniaAdmin);
        admin.setRol("admin");
        admin.setOnboardingCompletado(true);
        usuarioService.guardarUsuario(admin);
        log.info("Administrador {} creado porque no existía ninguno.", emailAdmin);
    }
}

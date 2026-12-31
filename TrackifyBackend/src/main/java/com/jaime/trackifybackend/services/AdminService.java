package com.jaime.trackifybackend.services;

import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Acciones del panel de administración sobre las cuentas, con sus protecciones:
 * un admin no puede degradarse, bloquearse ni borrarse a sí mismo, así que
 * nunca puede quedarse la aplicación sin ningún administrador.
 */
@Service
public class AdminService {

    private static final java.util.regex.Pattern EMAIL = java.util.regex.Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UsuarioRepository usuarioRepository;
    private final DetallesUsuarioService usuarioService;

    public AdminService(UsuarioRepository usuarioRepository, DetallesUsuarioService usuarioService) {
        this.usuarioRepository = usuarioRepository;
        this.usuarioService = usuarioService;
    }

    public Usuario usuario(Long id) {
        return usuarioRepository.findById(id).orElseThrow(() -> ErrorUsuario.noEncontrado("Usuario no encontrado"));
    }

    @Transactional
    public void editar(Usuario objetivo, String nombre, String email, String pais, String biografia) {
        String correo = email == null ? "" : email.trim().toLowerCase();
        if (!EMAIL.matcher(correo).matches()) throw ErrorUsuario.datos("Correo no válido");
        if (!correo.equalsIgnoreCase(objetivo.getEmail()) && usuarioService.existeEmail(correo)) {
            throw ErrorUsuario.datos("Ya hay otra cuenta con ese correo");
        }
        if (nombre != null && nombre.trim().length() > 60) throw ErrorUsuario.datos("El nombre no puede pasar de 60 caracteres");
        if (biografia != null && biografia.trim().length() > 250) throw ErrorUsuario.datos("La descripción no puede pasar de 250 caracteres");
        objetivo.setNombre(nombre == null ? "" : nombre.trim());
        objetivo.setEmail(correo);
        objetivo.setPais(pais == null ? "" : pais.trim());
        objetivo.setBiografia(biografia == null ? "" : biografia.trim());
        usuarioRepository.save(objetivo);
    }

    @Transactional
    public void cambiarRol(Usuario admin, Usuario objetivo, boolean hacerAdmin) {
        if (!hacerAdmin) noSobreSiMismo(admin, objetivo, "No puedes quitarte el rol de administrador a ti mismo");
        objetivo.setRol(hacerAdmin ? "admin" : "usuario");
        usuarioRepository.save(objetivo);
    }

    @Transactional
    public void cambiarBloqueo(Usuario admin, Usuario objetivo, boolean bloquear) {
        if (bloquear) noSobreSiMismo(admin, objetivo, "No puedes bloquear tu propia cuenta");
        objetivo.setBloqueado(bloquear);
        usuarioRepository.save(objetivo);
    }

    @Transactional
    public void eliminar(Usuario admin, Usuario objetivo) {
        noSobreSiMismo(admin, objetivo, "Tu propia cuenta se borra desde tu perfil, no desde el panel");
        usuarioService.eliminar(objetivo);
    }

    private void noSobreSiMismo(Usuario admin, Usuario objetivo, String mensaje) {
        if (admin.getId().equals(objetivo.getId())) throw new ErrorUsuario(HttpStatus.FORBIDDEN, mensaje);
    }
}

package com.jaime.trackifybackend.controllers.web;

import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Mete el usuario con sesión iniciada en todas las vistas web (cabecera, avatar...). */
@ControllerAdvice(basePackages = "com.jaime.trackifybackend.controllers.web")
public class ModeloComun {

    private final DetallesUsuarioService usuarioService;

    public ModeloComun(DetallesUsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @ModelAttribute("usuario")
    public Usuario usuario() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return usuarioService.usuarioActual(auth);
    }

    /**
     * Genera el token CSRF antes de pintar la página: si se creara a mitad del HTML
     * (al llegar al primer formulario) la respuesta ya estaría enviada y no se podría
     * guardar en la sesión.
     */
    @ModelAttribute
    public void prepararCsrf(CsrfToken csrfToken) {
        if (csrfToken != null) csrfToken.getToken();
    }
}

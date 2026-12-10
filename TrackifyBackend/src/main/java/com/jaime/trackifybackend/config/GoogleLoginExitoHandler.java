package com.jaime.trackifybackend.config;

import com.jaime.trackifybackend.models.Usuario;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;

import com.jaime.trackifybackend.services.DetallesUsuarioService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Tras entrar con Google en la web: crea el usuario en la BD si es nuevo
 * (o le pone la foto de Google si no tenía) y le manda al panel
 * (o a la página que intentaba abrir antes de iniciar sesión).
 */
@Component
public class GoogleLoginExitoHandler extends SavedRequestAwareAuthenticationSuccessHandler {

    private final DetallesUsuarioService usuarioService;

    public GoogleLoginExitoHandler(DetallesUsuarioService usuarioService) {
        this.usuarioService = usuarioService;
        setDefaultTargetUrl("/panel");
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws ServletException, IOException {
        if (authentication.getPrincipal() instanceof OAuth2User google) {
            Usuario usuario = usuarioService.procesarLoginGoogle(
                    google.getAttribute("email"),
                    google.getAttribute("name"),
                    google.getAttribute("picture")
            );
            if (usuario.isBloqueado()) {
                new SecurityContextLogoutHandler().logout(request, response, authentication);
                response.sendRedirect(request.getContextPath() + "/login?bloqueada");
                return;
            }
        }
        super.onAuthenticationSuccess(request, response, authentication);
    }
}

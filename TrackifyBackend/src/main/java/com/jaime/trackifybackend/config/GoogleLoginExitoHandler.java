package com.jaime.trackifybackend.config;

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
            usuarioService.procesarLoginGoogle(
                    google.getAttribute("email"),
                    google.getAttribute("name"),
                    google.getAttribute("picture")
            );
        }
        super.onAuthenticationSuccess(request, response, authentication);
    }
}

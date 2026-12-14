package com.jaime.trackifybackend.config;

import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Web: si un admin bloquea (o borra) a alguien que tenía la sesión abierta,
 * o si se cambia la contraseña desde otro sitio, en su siguiente petición
 * se le cierra la sesión y vuelve al login.
 * No es un @Component a propósito: solo se añade a la cadena de la web.
 */
public class CuentaBloqueadaFilter extends OncePerRequestFilter {

    static final String ATRIBUTO_VERSION = "versionSesion";

    private final DetallesUsuarioService usuarioService;

    public CuentaBloqueadaFilter(DetallesUsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String ruta = request.getRequestURI().substring(request.getContextPath().length());
        boolean recurso = ruta.startsWith("/css/") || ruta.startsWith("/js/") || ruta.startsWith("/img/");

        boolean conSesion = auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken);
        if (recurso || !conSesion) {
            filterChain.doFilter(request, response);
            return;
        }

        Usuario usuario = usuarioService.usuarioActual(auth);
        if (usuario == null) {
            // Sesión de una cuenta que ya no existe (la borró un admin)
            cerrar(request, response, auth, "/login?eliminada");
            return;
        }
        if (usuario.isBloqueado()) {
            cerrar(request, response, auth, "/login?bloqueada");
            return;
        }
        // La sesión guarda la versión con la que empezó; si la contraseña cambió después, ya no vale
        HttpSession sesion = request.getSession();
        Object version = sesion.getAttribute(ATRIBUTO_VERSION);
        if (version == null) {
            sesion.setAttribute(ATRIBUTO_VERSION, usuario.getVersionSesion());
        } else if ((int) version != usuario.getVersionSesion()) {
            cerrar(request, response, auth, "/login?contraseniaCambiada");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private void cerrar(HttpServletRequest request, HttpServletResponse response,
                        Authentication auth, String destino) throws IOException {
        new SecurityContextLogoutHandler().logout(request, response, auth);
        Cookie recordarme = new Cookie("remember-me", "");
        recordarme.setMaxAge(0);
        recordarme.setPath("/");
        response.addCookie(recordarme);
        response.sendRedirect(request.getContextPath() + destino);
    }
}

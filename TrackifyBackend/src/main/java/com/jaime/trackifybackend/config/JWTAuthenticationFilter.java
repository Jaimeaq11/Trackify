package com.jaime.trackifybackend.config;

import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import com.jaime.trackifybackend.services.JWTService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class JWTAuthenticationFilter extends OncePerRequestFilter {

    @Autowired
    private JWTService jwtService;

    @Autowired
    private DetallesUsuarioService detallesUsuarioService;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);
            if (jwtService.esTokenValido(token) && SecurityContextHolder.getContext().getAuthentication() == null) {
                try {
                    String email = jwtService.extraerEmail(token);
                    UserDetails userDetails = detallesUsuarioService.loadUserByUsername(email);
                    if (!userDetails.isEnabled()) {
                        // Cuenta bloqueada por un admin: la petición sigue sin autenticar (401)
                        filterChain.doFilter(request, response);
                        return;
                    }
                    Usuario usuario = detallesUsuarioService.buscarUsuarioPorEmail(email);
                    if (usuario == null || usuario.getVersionSesion() != jwtService.extraerVersion(token)) {
                        // Token de antes de cambiar la contraseña: ya no vale (401 y la app vuelve al login)
                        filterChain.doFilter(request, response);
                        return;
                    }

                    UsernamePasswordAuthenticationToken authToken =
                            new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    SecurityContextHolder.getContext().setAuthentication(authToken);
                } catch (UsernameNotFoundException ex) {
                    // Si el token pertenece a un usuario eliminado/inexistente, continuamos sin autenticar
                    // para que Spring Security devuelva 401/403 en lugar de un 500.
                    SecurityContextHolder.clearContext();
                }
            }
        }

        filterChain.doFilter(request, response);
    }
}
package com.jaime.trackifybackend.controllers.web;

import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import com.jaime.trackifybackend.services.VerificacionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Optional;

/**
 * Verificar el correo tras registrarse: el enlace del correo y reenviarlo.
 * Si el móvil tiene la app instalada, Android abre el enlace en la app (App Links)
 * y esta página no llega a cargarse; si no, se verifica aquí y se entra directamente.
 */
@Controller
public class VerificarController {

    private final VerificacionService verificacionService;
    private final DetallesUsuarioService usuarioService;
    private final SecurityContextRepository securityContextRepository;

    public VerificarController(VerificacionService verificacionService, DetallesUsuarioService usuarioService,
                               SecurityContextRepository securityContextRepository) {
        this.verificacionService = verificacionService;
        this.usuarioService = usuarioService;
        this.securityContextRepository = securityContextRepository;
    }

    /** El enlace del correo. Si vale, se abre la sesión y se entra; si no, se explica y se ofrece reenviarlo. */
    @GetMapping("/verificar")
    public String verificar(@RequestParam(defaultValue = "") String token, Model model,
                            HttpServletRequest request, HttpServletResponse response) {
        Optional<Usuario> verificado = verificacionService.verificar(token);
        if (verificado.isEmpty()) {
            model.addAttribute("invalido", true);
            return "auth/verificar";
        }
        Usuario usuario = verificado.get();
        iniciarSesion(usuario, request, response);
        return usuario.isOnboardingCompletado() ? "redirect:/panel" : "redirect:/bienvenida";
    }

    @GetMapping("/reenviar-verificacion")
    public String formulario() {
        return "auth/verificar";
    }

    @PostMapping("/reenviar-verificacion")
    public String reenviar(@RequestParam(defaultValue = "") String email, Model model) {
        verificacionService.reenviar(email);
        // Siempre el mismo mensaje: no revelamos qué correos están registrados
        model.addAttribute("enviado", true);
        model.addAttribute("email", email.trim());
        return "auth/verificar";
    }

    /** El enlace del correo ya demuestra quién es: se abre la sesión web sin pedir la contraseña. */
    private void iniciarSesion(Usuario usuario, HttpServletRequest request, HttpServletResponse response) {
        UserDetails detalles = usuarioService.loadUserByUsername(usuario.getEmail());
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                detalles, null, detalles.getAuthorities()));
        SecurityContextHolder.setContext(contexto);
        request.getSession(true);
        request.changeSessionId(); // sesión nueva: evita reutilizar una id de sesión anterior
        securityContextRepository.saveContext(contexto, request, response);
    }
}

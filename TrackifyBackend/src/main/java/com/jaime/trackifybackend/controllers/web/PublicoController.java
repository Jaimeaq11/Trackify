package com.jaime.trackifybackend.controllers.web;

import com.jaime.trackifybackend.DTO.RegistroUsuarioDTO;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

/** Páginas públicas: landing, inicio de sesión y registro. */
@Controller
public class PublicoController {

    private final DetallesUsuarioService usuarioService;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;

    public PublicoController(DetallesUsuarioService usuarioService,
                             AuthenticationManager authenticationManager,
                             SecurityContextRepository securityContextRepository) {
        this.usuarioService = usuarioService;
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
    }

    @GetMapping("/")
    public String landing() {
        return "landing";
    }

    @GetMapping("/login")
    public String login(Authentication auth) {
        return usuarioService.usuarioActual(auth) != null ? "redirect:/panel" : "auth/login";
    }

    @GetMapping("/registro")
    public String registro(Authentication auth, Model model) {
        if (usuarioService.usuarioActual(auth) != null) return "redirect:/panel";
        model.addAttribute("registro", new RegistroUsuarioDTO());
        return "auth/registro";
    }

    @PostMapping("/registro")
    public String registrar(@Valid @ModelAttribute("registro") RegistroUsuarioDTO dto,
                            BindingResult result,
                            HttpServletRequest request,
                            HttpServletResponse response) {

        String email = dto.getEmail() == null ? "" : dto.getEmail().trim().toLowerCase();
        dto.setEmail(email);

        if (!dto.getContrasenia().equals(dto.getConfirmarContrasenia())) {
            result.rejectValue("confirmarContrasenia", "noCoinciden", "Las contraseñas no coinciden");
        }
        if (!email.isEmpty() && usuarioService.existeEmail(email)) {
            result.rejectValue("email", "existe", "Ya hay una cuenta con este correo");
        }
        if (result.hasErrors()) {
            return "auth/registro";
        }

        Usuario nuevo = new Usuario();
        nuevo.setNombre(dto.getNombre().trim());
        nuevo.setEmail(email);
        nuevo.setContrasenia(dto.getContrasenia());
        nuevo.setFotoURL("");
        nuevo.setOnboardingCompletado(false);
        usuarioService.guardarUsuario(nuevo);

        // Inicio de sesión automático para entrar directo sin pasar por el login
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, dto.getContrasenia()));
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(auth);
        SecurityContextHolder.setContext(contexto);
        request.getSession(true);
        request.changeSessionId();
        securityContextRepository.saveContext(contexto, request, response);

        return "redirect:/bienvenida";
    }
}

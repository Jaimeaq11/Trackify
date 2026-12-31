package com.jaime.trackifybackend.controllers.web;

import com.jaime.trackifybackend.DTO.RegistroUsuarioDTO;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import com.jaime.trackifybackend.services.VerificacionService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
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
    private final VerificacionService verificacionService;
    private final String contacto;

    public PublicoController(DetallesUsuarioService usuarioService, VerificacionService verificacionService,
                             @Value("${app.contacto:}") String contacto) {
        this.contacto = contacto;
        this.usuarioService = usuarioService;
        this.verificacionService = verificacionService;
    }

    @GetMapping("/")
    public String landing() {
        return "landing";
    }

    @GetMapping("/login")
    public String login(Authentication auth, Model model) {
        model.addAttribute("contacto", contacto.isBlank() ? null : contacto);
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
                            Model model) {

        String email = dto.getEmail() == null ? "" : dto.getEmail().trim().toLowerCase();
        dto.setEmail(email);

        if (!dto.getContrasenia().equals(dto.getConfirmarContrasenia())) {
            result.rejectValue("confirmarContrasenia", "noCoinciden", "Las contraseñas no coinciden");
        }
        if (!email.isEmpty() && verificacionService.emailOcupado(email)) {
            result.rejectValue("email", "existe", "Ya hay una cuenta con este correo");
        }
        if (result.hasErrors()) {
            return "auth/registro";
        }

        // La cuenta nace sin verificar: no se entra hasta pulsar el enlace del correo
        verificacionService.registrar(dto.getNombre(), email, dto.getContrasenia());
        model.addAttribute("enviado", true);
        model.addAttribute("email", email);
        return "auth/verificar";
    }
}

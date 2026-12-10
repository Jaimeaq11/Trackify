package com.jaime.trackifybackend.controllers.web;

import com.jaime.trackifybackend.services.RecuperacionService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Recuperar la contraseña: pedir el enlace por correo y elegir una nueva. La app Android abre estas páginas. */
@Controller
public class RecuperarController {

    private final RecuperacionService recuperacionService;

    public RecuperarController(RecuperacionService recuperacionService) {
        this.recuperacionService = recuperacionService;
    }

    @GetMapping("/recuperar")
    public String recuperar() {
        return "auth/recuperar";
    }

    @PostMapping("/recuperar")
    public String enviar(@RequestParam(defaultValue = "") String email, Model model) {
        recuperacionService.solicitar(email);
        // Siempre el mismo mensaje: no revelamos si el correo está registrado
        model.addAttribute("enviado", true);
        model.addAttribute("email", email.trim());
        return "auth/recuperar";
    }

    @GetMapping("/restablecer")
    public String restablecer(@RequestParam(defaultValue = "") String token, Model model) {
        model.addAttribute("token", token);
        model.addAttribute("valido", recuperacionService.validar(token).isPresent());
        return "auth/restablecer";
    }

    @PostMapping("/restablecer")
    public String guardar(@RequestParam(defaultValue = "") String token,
                          @RequestParam(defaultValue = "") String contrasenia,
                          @RequestParam(defaultValue = "") String confirmarContrasenia,
                          Model model) {
        model.addAttribute("token", token);
        model.addAttribute("valido", true);
        if (contrasenia.length() < 6) {
            model.addAttribute("error", "La contraseña debe tener al menos 6 caracteres");
            return "auth/restablecer";
        }
        if (!contrasenia.equals(confirmarContrasenia)) {
            model.addAttribute("error", "Las contraseñas no coinciden");
            return "auth/restablecer";
        }
        if (!recuperacionService.restablecer(token, contrasenia)) {
            model.addAttribute("valido", false);
            return "auth/restablecer";
        }
        return "redirect:/login?restablecida";
    }
}

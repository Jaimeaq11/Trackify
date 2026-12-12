package com.jaime.trackifybackend.controllers.web;

import com.jaime.trackifybackend.services.VerificacionService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Verificar el correo tras registrarse: el enlace del correo y reenviarlo. La app Android usa el mismo enlace. */
@Controller
public class VerificarController {

    private final VerificacionService verificacionService;

    public VerificarController(VerificacionService verificacionService) {
        this.verificacionService = verificacionService;
    }

    /** El enlace del correo. Si vale, al login con aviso; si no, se explica y se ofrece reenviarlo. */
    @GetMapping("/verificar")
    public String verificar(@RequestParam(defaultValue = "") String token, Model model) {
        if (verificacionService.verificar(token)) {
            return "redirect:/login?verificada";
        }
        model.addAttribute("invalido", true);
        return "auth/verificar";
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
}

package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.DTO.RegistroUsuarioDTO;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.ui.Model;
import com.jaime.trackifybackend.models.Usuario;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/usuario")
public class UserController {

    @GetMapping("/editar")
    public String mostrarFormularioEditarPerfil(Model model, @AuthenticationPrincipal Usuario usuarioLogueado) {

        RegistroUsuarioDTO usuarioDTO = new RegistroUsuarioDTO();
        usuarioDTO.setNombre(usuarioLogueado.getNombre());
        usuarioDTO.setEmail(usuarioLogueado.getEmail());

        model.addAttribute("usuarioDTO", usuarioDTO);
        return "editar_perfil";
    }
}
package com.jaime.eltumbometro.controllers;

import com.jaime.eltumbometro.DTO.RegistroUsuarioDTO;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.ui.Model;
import com.jaime.eltumbometro.models.Usuario;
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
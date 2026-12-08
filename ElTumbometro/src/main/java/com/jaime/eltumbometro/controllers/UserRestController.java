package com.jaime.eltumbometro.controllers;

import com.jaime.eltumbometro.models.Usuario;
import com.jaime.eltumbometro.repositories.UsuarioRepository;
import com.jaime.eltumbometro.services.DetallesUsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/usuario")
public class UserRestController {

    @Autowired
    private DetallesUsuarioService usuarioService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @PutMapping("/perfil")
    public ResponseEntity<?> actualizarPerfil(
            @RequestBody Map<String, String> datos,
            Authentication authentication) {

        String emailReal = authentication.getName();
        Usuario usuario = usuarioService.buscarUsuarioPorEmail(emailReal);
        if (usuario == null) {
            return ResponseEntity.badRequest().body("Usuario no encontrado");
        }

        usuario.setNombre(datos.getOrDefault("nombre", ""));
        usuario.setPais(datos.getOrDefault("pais", ""));
        usuario.setBiografia(datos.getOrDefault("biografia", ""));
        usuario.setFotoURL(datos.getOrDefault("fotoURL", ""));
        usuario.setOnboardingCompletado(true);

        usuarioRepository.save(usuario);
        return ResponseEntity.ok().build();
    }
}
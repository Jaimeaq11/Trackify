package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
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

    // Elimina la cuenta del usuario autenticado (el email sale del JWT, así que
    // cada uno solo puede borrarse a sí mismo). Por la cascada de Usuario se
    // borran también sus rutas con todos sus puntos.
    @DeleteMapping
    @Transactional
    public ResponseEntity<?> eliminarCuenta(Authentication authentication) {
        Usuario usuario = usuarioService.buscarUsuarioPorEmail(authentication.getName());
        if (usuario == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Usuario no encontrado");
        }

        usuarioRepository.delete(usuario);
        return ResponseEntity.noContent().build();
    }
}
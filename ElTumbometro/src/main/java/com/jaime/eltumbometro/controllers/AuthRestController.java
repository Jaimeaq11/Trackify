package com.jaime.eltumbometro.controllers;

import com.jaime.eltumbometro.DTO.AuthResponseDTO;
import com.jaime.eltumbometro.DTO.LoginRequestDTO;
import com.jaime.eltumbometro.DTO.RegistroMovilDTO;
import com.jaime.eltumbometro.models.Usuario;
import com.jaime.eltumbometro.services.DetallesUsuarioService;
import com.jaime.eltumbometro.services.JWTService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthRestController {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JWTService jwtService;

    @Autowired
    private DetallesUsuarioService usuarioService;

    @PostMapping("/login")
    public ResponseEntity<?> loginMovil(@RequestBody LoginRequestDTO request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getEmail(), request.getContrasenia())
            );

            Usuario usuario = usuarioService.buscarUsuarioPorEmail(request.getEmail());
            String token = jwtService.generarToken(usuario.getEmail());

            return ResponseEntity.ok(new AuthResponseDTO(
                    token,
                    usuario.getNombre(),
                    usuario.getEmail(),
                    usuario.getPais(),
                    usuario.getBiografia(),
                    usuario.getFotoURL(),
                    usuario.isOnboardingCompletado()
            ));

        } catch (AuthenticationException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Correo o contraseña incorrectos");
        }
    }

    @PostMapping("/registro")
    public ResponseEntity<?> registrarMovil(@RequestBody RegistroMovilDTO dto) {
        if (dto.getEmail() == null || dto.getEmail().isBlank()) {
            return ResponseEntity.badRequest().body("El correo es obligatorio");
        }
        if (dto.getContrasenia() == null || dto.getContrasenia().length() < 6) {
            return ResponseEntity.badRequest().body("La contraseña debe tener al menos 6 caracteres");
        }
        if (usuarioService.existeEmail(dto.getEmail().trim())) {
            return ResponseEntity.badRequest().body("Este correo ya está registrado");
        }

        Usuario nuevoUsuario = new Usuario();
        nuevoUsuario.setNombre(dto.getNombre() != null ? dto.getNombre().trim() : "");
        nuevoUsuario.setEmail(dto.getEmail().trim());
        nuevoUsuario.setContrasenia(dto.getContrasenia());
        nuevoUsuario.setFotoURL("");
        nuevoUsuario.setOnboardingCompletado(false);

        usuarioService.guardarUsuario(nuevoUsuario);

        String token = jwtService.generarToken(nuevoUsuario.getEmail());
        return ResponseEntity.ok(new AuthResponseDTO(
                token,
                nuevoUsuario.getNombre(),
                nuevoUsuario.getEmail(),
                nuevoUsuario.getPais(),
                nuevoUsuario.getBiografia(),
                nuevoUsuario.getFotoURL(),
                nuevoUsuario.isOnboardingCompletado()
        ));
    }
}
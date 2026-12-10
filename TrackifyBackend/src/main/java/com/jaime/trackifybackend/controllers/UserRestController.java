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

import com.jaime.trackifybackend.services.ISubirArchivosService;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.Map;

@RestController
@RequestMapping("/api/usuario")
public class UserRestController {

    @Autowired
    private DetallesUsuarioService usuarioService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private ISubirArchivosService almacen;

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
        // fotoURL: "" = quitar; una URL https (subida con POST /api/usuario/foto o de Google) = poner;
        // cualquier otra cosa (ej. una ruta local del móvil) no se guarda, porque nadie más podría verla
        String foto = datos.getOrDefault("fotoURL", "");
        if (foto == null || foto.isBlank()) {
            almacen.borrar(usuario.getFotoURL());
            usuario.setFotoURL("");
        } else if (foto.startsWith("https://") && !foto.equals(usuario.getFotoURL())) {
            if (!almacen.esNuestra(foto) || foto.contains("/perfiles/")) {
                almacen.borrar(usuario.getFotoURL());
                usuario.setFotoURL(foto);
            }
        }
        usuario.setOnboardingCompletado(true);

        usuarioRepository.save(usuario);
        return ResponseEntity.ok().build();
    }

    /** Sube la foto de perfil (ya recortada en el móvil) y la deja puesta. Devuelve {"fotoURL": "..."}. */
    @PostMapping(value = "/foto", consumes = "multipart/form-data")
    public ResponseEntity<?> subirFoto(@RequestParam("foto") MultipartFile foto, Authentication authentication) {
        Usuario usuario = usuarioService.buscarUsuarioPorEmail(authentication.getName());
        if (usuario == null) return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Usuario no encontrado");
        String error = ISubirArchivosService.errorImagen(foto);
        if (error != null) return ResponseEntity.badRequest().body(error);
        try {
            String url = almacen.subir(foto, "perfiles");
            almacen.borrar(usuario.getFotoURL());
            usuario.setFotoURL(url);
            usuarioRepository.save(usuario);
            return ResponseEntity.ok(Map.of("fotoURL", url));
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body("No se pudo guardar la foto. Inténtalo de nuevo.");
        }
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

        usuarioService.eliminar(usuario);
        return ResponseEntity.noContent().build();
    }
}
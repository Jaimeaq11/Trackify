package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.DTO.NuevaRutaDTO;
import com.jaime.trackifybackend.models.Datos;
import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.RutaRepository;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;

import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/rutas")
public class RutaController {

    @Autowired
    private RutaRepository rutaRepository;

    @Autowired
    private DetallesUsuarioService usuarioService;

    // 1. Android llama aquí al pulsar "Finalizar Ruta"
    @PostMapping
    public ResponseEntity<?> guardarRuta(@RequestBody NuevaRutaDTO dto, Authentication authentication) {
        String email = authentication.getName(); // Extraído del Token JWT
        Usuario usuario = usuarioService.buscarUsuarioPorEmail(email);
        if (usuario == null) {
            return ResponseEntity.badRequest().body("Usuario no encontrado");
        }

        Ruta ruta = new Ruta();
        ruta.setNombre(dto.getNombre());
        ruta.setDescripcion(dto.getDescripcion());
        ruta.setFecha(dto.getFecha());
        ruta.setHoraInicio(dto.getHoraInicio());
        ruta.setHoraFin(dto.getHoraFin());
        ruta.setDistanciaKm(dto.getDistanciaKm());
        ruta.setDuracionSegundos(dto.getDuracionSegundos());
        ruta.setVelocidadMaxima(dto.getVelocidadMaxima());
        ruta.setInclinacionMaxima(dto.getInclinacionMaxima());
        ruta.setUsuario(usuario);

        if (dto.getPuntos() != null) {
            List<Datos> listaPuntos = new ArrayList<>();
            for (var punto : dto.getPuntos()) {
                Datos dato = new Datos();
                dato.setLatitud(punto.getLatitud());
                dato.setLongitud(punto.getLongitud());
                dato.setVelocidad(punto.getVelocidad());
                dato.setInclinacion(punto.getInclinacion());
                dato.setHora(punto.getHora());
                dato.setRuta(ruta);
                listaPuntos.add(dato);
            }
            ruta.setPuntos(listaPuntos);
        }

        Ruta guardada = rutaRepository.save(ruta);
        return ResponseEntity.ok(guardada.getId());
    }

    // 2. Android o la Web llaman aquí para listar las rutas de un usuario
    @GetMapping
    public ResponseEntity<?> obtenerMisRutas(Authentication authentication) {
        String email = authentication.getName();
        Usuario usuario = usuarioService.buscarUsuarioPorEmail(email);
        return ResponseEntity.ok(rutaRepository.findByUsuarioOrderByFechaDesc(usuario));
    }

    // 2b. Puntos GPS de una ruta (para pintar la trazada en el mapa del detalle)
    @GetMapping("/{id}/puntos")
    @Transactional(readOnly = true)
    public ResponseEntity<?> obtenerPuntosRuta(@PathVariable Long id, Authentication authentication) {
        Usuario usuario = usuarioService.buscarUsuarioPorEmail(authentication.getName());
        if (usuario == null) {
            return ResponseEntity.badRequest().body("Usuario no encontrado");
        }

        Ruta ruta = rutaRepository.findById(id).orElse(null);
        if (ruta == null) {
            return ResponseEntity.notFound().build();
        }
        if (!ruta.getUsuario().getId().equals(usuario.getId())) {
            return ResponseEntity.status(403).body("No tienes permiso para ver esta ruta");
        }

        // Ordenados por id = orden en que se grabaron
        List<Datos> puntos = new ArrayList<>(ruta.getPuntos());
        puntos.sort(Comparator.comparing(Datos::getId));
        return ResponseEntity.ok(puntos);
    }

    // 3. Actualizar nombre y descripción de una ruta existente
    @PutMapping("/{id}")
    public ResponseEntity<?> actualizarRuta(
            @PathVariable Long id,
            @RequestBody ActualizarRutaRequest request,
            Authentication authentication) {
        String email = authentication.getName();
        Usuario usuario = usuarioService.buscarUsuarioPorEmail(email);
        if (usuario == null) {
            return ResponseEntity.badRequest().body("Usuario no encontrado");
        }

        Ruta ruta = rutaRepository.findById(id).orElse(null);
        if (ruta == null) {
            return ResponseEntity.notFound().build();
        }
        if (!ruta.getUsuario().getId().equals(usuario.getId())) {
            return ResponseEntity.status(403).body("No tienes permiso para editar esta ruta");
        }

        if (request.getNombre() == null || request.getNombre().isBlank()) {
            return ResponseEntity.badRequest().body("El nombre de la ruta es obligatorio");
        }

        ruta.setNombre(request.getNombre().trim());
        ruta.setDescripcion(request.getDescripcion() != null ? request.getDescripcion().trim() : "");
        Ruta actualizada = rutaRepository.save(ruta);
        return ResponseEntity.ok(actualizada);
    }

    // 4. Eliminar una ruta existente
    @DeleteMapping("/{id}")
    public ResponseEntity<?> eliminarRuta(@PathVariable Long id, Authentication authentication) {
        String email = authentication.getName();
        Usuario usuario = usuarioService.buscarUsuarioPorEmail(email);
        if (usuario == null) {
            return ResponseEntity.badRequest().body("Usuario no encontrado");
        }

        Ruta ruta = rutaRepository.findById(id).orElse(null);
        if (ruta == null) {
            return ResponseEntity.notFound().build();
        }
        if (!ruta.getUsuario().getId().equals(usuario.getId())) {
            return ResponseEntity.status(403).body("No tienes permiso para eliminar esta ruta");
        }

        rutaRepository.delete(ruta);
        return ResponseEntity.noContent().build();
    }

    public static class ActualizarRutaRequest {
        private String nombre;
        private String descripcion;

        public String getNombre() {
            return nombre;
        }

        public void setNombre(String nombre) {
            this.nombre = nombre;
        }

        public String getDescripcion() {
            return descripcion;
        }

        public void setDescripcion(String descripcion) {
            this.descripcion = descripcion;
        }
    }
}
package com.jaime.trackifybackend.controllers;

import jakarta.validation.Valid;
import com.jaime.trackifybackend.DTO.NuevaRutaDTO;
import com.jaime.trackifybackend.comunidad.repositorios.PublicacionRepository;
import com.jaime.trackifybackend.models.Datos;
import com.jaime.trackifybackend.models.Dispositivo;
import com.jaime.trackifybackend.models.Moto;
import com.jaime.trackifybackend.repositories.DispositivoRepository;
import com.jaime.trackifybackend.repositories.MotoRepository;
import com.jaime.trackifybackend.services.ErrorUsuario;
import com.jaime.trackifybackend.services.RutaService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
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
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/rutas")
public class RutaController {

    @Autowired
    private RutaRepository rutaRepository;

    @Autowired
    private DetallesUsuarioService usuarioService;

    @Autowired
    private MotoRepository motoRepository;

    @Autowired
    private DispositivoRepository dispositivoRepository;

    @Autowired
    private RutaService rutaService;

    @Autowired
    private PublicacionRepository publicacionRepository;

    // 1. Android llama aquí al pulsar "Finalizar Ruta"
    @PostMapping
    public ResponseEntity<?> guardarRuta(@Valid @RequestBody NuevaRutaDTO dto, Authentication authentication) {
        String email = authentication.getName(); // Extraído del Token JWT
        Usuario usuario = usuarioService.buscarUsuarioPorEmail(email);
        if (usuario == null) {
            return ResponseEntity.badRequest().body("Usuario no encontrado");
        }

        String clave = dto.getClaveSubida() == null || dto.getClaveSubida().isBlank() ? null : dto.getClaveSubida();
        if (clave != null) {
            Ruta yaGuardada = rutaRepository.findByUsuarioAndClaveSubida(usuario, clave).orElse(null);
            if (yaGuardada != null) return ResponseEntity.ok(yaGuardada.getId());
        }

        Ruta ruta = new Ruta();
        ruta.setClaveSubida(clave);
        ruta.setNombre(dto.getNombre());
        ruta.setDescripcion(dto.getDescripcion());
        ruta.setFecha(dto.getFecha());
        ruta.setHoraInicio(dto.getHoraInicio());
        ruta.setHoraFin(dto.getHoraFin());
        ruta.setDistanciaKm(dto.getDistanciaKm());
        ruta.setDuracionSegundos(dto.getDuracionSegundos());
        ruta.setDuracionTotalSegundos(dto.getDuracionTotalSegundos());
        ruta.setVelocidadMaxima(dto.getVelocidadMaxima());
        ruta.setInclinacionMaxima(dto.getInclinacionMaxima());
        ruta.setInclinacionMaxIzquierda(dto.getInclinacionMaxIzquierda());
        ruta.setInclinacionMaxDerecha(dto.getInclinacionMaxDerecha());
        ruta.setOrigen(dto.getOrigen());
        ruta.setUsuario(usuario);
        ruta.setMoto(motoDeLaRuta(dto, usuario));

        try {
            Ruta guardada = rutaService.guardar(ruta, dto.getPuntos() == null ? List.of() : dto.getPuntos());
            return ResponseEntity.ok(guardada.getId());
        } catch (DataIntegrityViolationException e) {
            // El primer intento seguía guardándose cuando llegó este: vale el suyo
            if (clave == null) throw e;
            return ResponseEntity.ok(rutaRepository.findByUsuarioAndClaveSubida(usuario, clave).orElseThrow(() -> e).getId());
        }
    }

    /**
     * La moto se saca del dispositivo con el que se grabó (si es del piloto y está en una moto);
     * si no, de la moto elegida a mano. Si nada cuadra, la ruta se guarda sin moto.
     */
    private Moto motoDeLaRuta(NuevaRutaDTO dto, Usuario usuario) {
        if (dto.getDispositivoSerie() != null && !dto.getDispositivoSerie().isBlank()) {
            Moto moto = dispositivoRepository.findBySerie(Dispositivo.normalizarSerie(dto.getDispositivoSerie()))
                    .filter(d -> d.getUsuario() != null && d.getUsuario().getId().equals(usuario.getId()))
                    .map(Dispositivo::getMoto)
                    .orElse(null);
            if (moto != null) return moto;
        }
        if (dto.getMotoId() != null) {
            return motoRepository.findByIdAndUsuario(dto.getMotoId(), usuario).orElse(null);
        }
        return null;
    }

    // 2. Android o la Web llaman aquí para listar las rutas de un usuario
    @GetMapping
    public ResponseEntity<?> obtenerMisRutas(Authentication authentication) {
        String email = authentication.getName();
        Usuario usuario = usuarioService.buscarUsuarioPorEmail(email);
        List<Ruta> rutas = rutaRepository.findByUsuarioOrderByFechaDescHoraInicioDesc(usuario);
        Set<Long> publicadas = publicacionRepository.rutasPublicadas(usuario.getId());
        rutas.forEach(r -> r.setPublicada(publicadas.contains(r.getId())));
        return ResponseEntity.ok(rutas);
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
        // motoId: null = no se toca, 0 = quitar la moto, otro = cambiar a esa moto (si es suya)
        if (request.getMotoId() != null) {
            if (request.getMotoId() == 0) {
                ruta.setMoto(null);
            } else {
                Moto moto = motoRepository.findByIdAndUsuario(request.getMotoId(), usuario).orElse(null);
                if (moto == null) return ResponseEntity.badRequest().body("Esa moto no es tuya");
                ruta.setMoto(moto);
            }
        }
        Ruta actualizada = rutaRepository.save(ruta);
        actualizada.setPublicada(publicacionRepository.existsByRuta(actualizada));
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

        rutaService.borrar(ruta);
        return ResponseEntity.noContent().build();
    }

    // 5. Fotos de la ruta (hasta 5)
    @GetMapping("/{id}/fotos")
    public ResponseEntity<?> fotos(@PathVariable Long id, Authentication authentication) {
        Ruta ruta = rutaPropia(id, authentication);
        return ResponseEntity.ok(rutaService.fotos(ruta));
    }

    @PostMapping(value = "/{id}/fotos", consumes = "multipart/form-data")
    public ResponseEntity<?> subirFoto(@PathVariable Long id, @RequestParam("foto") MultipartFile foto,
                                       Authentication authentication) throws IOException {
        Ruta ruta = rutaPropia(id, authentication);
        return ResponseEntity.ok(rutaService.anadirFoto(ruta, foto));
    }

    @DeleteMapping("/{id}/fotos/{fotoId}")
    public ResponseEntity<?> borrarFoto(@PathVariable Long id, @PathVariable Long fotoId, Authentication authentication) {
        Ruta ruta = rutaPropia(id, authentication);
        rutaService.borrarFoto(ruta, fotoId);
        return ResponseEntity.noContent().build();
    }

    private Ruta rutaPropia(Long id, Authentication authentication) {
        Usuario usuario = usuarioService.buscarUsuarioPorEmail(authentication.getName());
        if (usuario == null) throw new ErrorUsuario(HttpStatus.UNAUTHORIZED, "Usuario no encontrado");
        Ruta ruta = rutaRepository.findById(id).orElseThrow(() -> ErrorUsuario.noEncontrado("Ruta no encontrada"));
        if (!ruta.getUsuario().getId().equals(usuario.getId())) {
            throw new ErrorUsuario(HttpStatus.FORBIDDEN, "No tienes permiso para esta ruta");
        }
        return ruta;
    }

    public static class ActualizarRutaRequest {
        private String nombre;
        private String descripcion;
        private Long motoId;

        public Long getMotoId() {
            return motoId;
        }

        public void setMotoId(Long motoId) {
            this.motoId = motoId;
        }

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
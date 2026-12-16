package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.DTO.Estadisticas;
import com.jaime.trackifybackend.DTO.MotoDTO;
import com.jaime.trackifybackend.models.Dispositivo;
import com.jaime.trackifybackend.models.Moto;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import com.jaime.trackifybackend.services.DispositivoService;
import com.jaime.trackifybackend.services.ErrorUsuario;
import com.jaime.trackifybackend.services.MotoService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** API de "Mis motos" y de los dispositivos Trackify vinculados (app Android). */
@RestController
@RequestMapping("/api")
public class MotoRestController {

    private final DetallesUsuarioService usuarioService;
    private final MotoService motoService;
    private final DispositivoService dispositivoService;

    public MotoRestController(DetallesUsuarioService usuarioService, MotoService motoService,
                              DispositivoService dispositivoService) {
        this.usuarioService = usuarioService;
        this.motoService = motoService;
        this.dispositivoService = dispositivoService;
    }

    // ---------- Motos ----------

    @GetMapping("/motos")
    public List<Moto> misMotos(Authentication auth) {
        return motoService.deUsuario(usuario(auth));
    }

    @PostMapping("/motos")
    public Moto crear(@RequestBody MotoDTO dto, Authentication auth) {
        return motoService.crear(usuario(auth), dto);
    }

    @GetMapping("/motos/{id}")
    public Map<String, Object> detalle(@PathVariable Long id, Authentication auth) {
        Moto moto = motoService.deUsuario(id, usuario(auth));
        Estadisticas e = motoService.estadisticas(moto);
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("rutas", e.rutas());
        stats.put("distanciaKm", e.distanciaKm());
        stats.put("segundos", e.segundos());
        stats.put("inclinacionMaxima", e.inclinacionMaxima());
        stats.put("inclinacionMaxIzquierda", e.inclinacionMaxIzquierda());
        stats.put("inclinacionMaxDerecha", e.inclinacionMaxDerecha());
        stats.put("velocidadMaxima", e.velocidadMaxima());

        Map<String, Object> respuesta = new LinkedHashMap<>();
        respuesta.put("moto", moto);
        respuesta.put("estadisticas", stats);
        return respuesta;
    }

    @PutMapping("/motos/{id}")
    public Moto editar(@PathVariable Long id, @RequestBody MotoDTO dto, Authentication auth) {
        return motoService.editar(motoService.deUsuario(id, usuario(auth)), dto);
    }

    @DeleteMapping("/motos/{id}")
    public ResponseEntity<Void> borrar(@PathVariable Long id, Authentication auth) {
        motoService.borrar(motoService.deUsuario(id, usuario(auth)));
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/motos/{id}/foto", consumes = "multipart/form-data")
    public Moto subirFoto(@PathVariable Long id, @RequestParam("foto") MultipartFile foto, Authentication auth) throws IOException {
        return motoService.ponerFoto(motoService.deUsuario(id, usuario(auth)), foto);
    }

    @DeleteMapping("/motos/{id}/foto")
    public Moto quitarFoto(@PathVariable Long id, Authentication auth) {
        return motoService.quitarFoto(motoService.deUsuario(id, usuario(auth)));
    }

    // ---------- Dispositivos ----------

    @GetMapping("/dispositivos")
    public List<Dispositivo> misDispositivos(Authentication auth) {
        return dispositivoService.deUsuario(usuario(auth));
    }

    /** Body: {"serie": "A1B2C3", "pin": "123456", "motoId": 4} */
    @PostMapping("/dispositivos/vincular")
    public Dispositivo vincular(@RequestBody Map<String, Object> body, Authentication auth) {
        Usuario usuario = usuario(auth);
        Object motoId = body.get("motoId");
        if (!(motoId instanceof Number numero)) throw ErrorUsuario.datos("Elige la moto");
        Moto moto = motoService.deUsuario(numero.longValue(), usuario);
        return dispositivoService.vincular(usuario, String.valueOf(body.getOrDefault("serie", "")),
                String.valueOf(body.getOrDefault("pin", "")), moto);
    }

    @PostMapping("/dispositivos/{serie}/desvincular")
    public ResponseEntity<Void> desvincular(@PathVariable String serie, Authentication auth) {
        dispositivoService.desvincular(usuario(auth), serie);
        return ResponseEntity.noContent().build();
    }

    private Usuario usuario(Authentication auth) {
        Usuario u = usuarioService.usuarioActual(auth);
        if (u == null) throw new ErrorUsuario(HttpStatus.UNAUTHORIZED, "Usuario no encontrado");
        return u;
    }
}

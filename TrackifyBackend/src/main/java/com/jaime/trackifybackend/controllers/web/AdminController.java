package com.jaime.trackifybackend.controllers.web;

import com.jaime.trackifybackend.DTO.Estadisticas;
import com.jaime.trackifybackend.models.Dispositivo;
import com.jaime.trackifybackend.models.Ruta;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.DispositivoRepository;
import com.jaime.trackifybackend.repositories.RutaRepository;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import com.jaime.trackifybackend.services.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.*;

/**
 * Panel de administración (/admin, solo rol ADMIN): resumen de la plataforma, usuarios,
 * rutas y dispositivos. Así no hace falta tocar la base de datos a mano.
 */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final DetallesUsuarioService usuarioService;
    private final UsuarioRepository usuarioRepository;
    private final RutaRepository rutaRepository;
    private final DispositivoRepository dispositivoRepository;
    private final AdminService adminService;
    private final RutaService rutaService;
    private final MotoService motoService;
    private final DispositivoService dispositivoService;
    private final RecuperacionService recuperacionService;

    public AdminController(DetallesUsuarioService usuarioService, UsuarioRepository usuarioRepository,
                           RutaRepository rutaRepository, DispositivoRepository dispositivoRepository,
                           AdminService adminService, RutaService rutaService, MotoService motoService,
                           DispositivoService dispositivoService, RecuperacionService recuperacionService) {
        this.usuarioService = usuarioService;
        this.usuarioRepository = usuarioRepository;
        this.rutaRepository = rutaRepository;
        this.dispositivoRepository = dispositivoRepository;
        this.adminService = adminService;
        this.rutaService = rutaService;
        this.motoService = motoService;
        this.dispositivoService = dispositivoService;
        this.recuperacionService = recuperacionService;
    }

    // ---------- Resumen ----------

    @GetMapping
    public String resumen(Model model) {
        List<Usuario> usuarios = usuarioRepository.findAll();
        List<Ruta> rutas = rutaRepository.findAllByOrderByFechaDescHoraInicioDesc();

        model.addAttribute("totalUsuarios", usuarios.size());
        model.addAttribute("totalAdmins", usuarios.stream().filter(Usuario::esAdmin).count());
        model.addAttribute("totalBloqueados", usuarios.stream().filter(Usuario::isBloqueado).count());
        model.addAttribute("stats", Estadisticas.de(rutas));
        model.addAttribute("totalDispositivos", dispositivoRepository.count());
        model.addAttribute("dispositivosVinculados", dispositivoRepository.countByUsuarioIsNotNull());
        model.addAttribute("registrosPorMes", registrosPorMes(usuarios));
        model.addAttribute("ultimasRutas", rutas.stream().limit(6).toList());
        model.addAttribute("ultimosUsuarios", usuarios.stream()
                .sorted(Comparator.comparing(Usuario::getId).reversed()).limit(6).toList());
        return "admin/resumen";
    }

    /** Altas de los últimos 6 meses, con el porcentaje respecto al mes con más altas (para las barras). */
    private List<Map<String, Object>> registrosPorMes(List<Usuario> usuarios) {
        YearMonth actual = YearMonth.now();
        Map<YearMonth, Long> cuenta = new LinkedHashMap<>();
        for (int i = 5; i >= 0; i--) cuenta.put(actual.minusMonths(i), 0L);
        for (Usuario u : usuarios) {
            LocalDate f = u.getFechaRegistro();
            if (f != null) cuenta.computeIfPresent(YearMonth.from(f), (k, v) -> v + 1);
        }
        long max = Math.max(1, Collections.max(cuenta.values()));
        List<Map<String, Object>> filas = new ArrayList<>();
        cuenta.forEach((mes, n) -> filas.add(Map.of(
                "mes", mes.getMonth().getDisplayName(TextStyle.SHORT, new Locale("es", "ES")),
                "n", n,
                "pct", Math.round(n * 100.0 / max))));
        return filas;
    }

    // ---------- Usuarios ----------

    @GetMapping("/usuarios")
    public String usuarios(@RequestParam(defaultValue = "") String q, Model model) {
        String filtro = q.trim().toLowerCase();
        List<Usuario> lista = usuarioRepository.findAllByOrderByIdDesc().stream()
                .filter(u -> filtro.isEmpty()
                        || u.getEmail().toLowerCase().contains(filtro)
                        || (u.getNombre() != null && u.getNombre().toLowerCase().contains(filtro)))
                .toList();
        model.addAttribute("usuarios", lista);
        model.addAttribute("q", q);
        return "admin/usuarios";
    }

    @GetMapping("/usuarios/{id}")
    public String usuario(@PathVariable Long id, Model model) {
        Usuario u = adminService.usuario(id);
        List<Ruta> rutas = rutaRepository.findByUsuarioOrderByFechaDescHoraInicioDesc(u);
        model.addAttribute("objetivo", u);
        model.addAttribute("rutas", rutas);
        model.addAttribute("stats", Estadisticas.de(rutas));
        model.addAttribute("motos", motoService.deUsuario(u));
        model.addAttribute("dispositivos", dispositivoService.deUsuario(u));
        model.addAttribute("paises", PerfilController.PAISES);
        return "admin/usuario";
    }

    @PostMapping("/usuarios/{id}/editar")
    public String editarUsuario(@PathVariable Long id, @RequestParam(defaultValue = "") String nombre,
                                @RequestParam(defaultValue = "") String email, @RequestParam(defaultValue = "") String pais,
                                @RequestParam(defaultValue = "") String biografia, RedirectAttributes redirect) {
        return accion(redirect, "/admin/usuarios/" + id, "Usuario actualizado",
                () -> adminService.editar(adminService.usuario(id), nombre, email, pais, biografia));
    }

    @PostMapping("/usuarios/{id}/rol")
    public String rol(@PathVariable Long id, @RequestParam boolean admin, Authentication auth, RedirectAttributes redirect) {
        return accion(redirect, "/admin/usuarios/" + id, admin ? "Ahora es administrador" : "Ya no es administrador",
                () -> adminService.cambiarRol(yo(auth), adminService.usuario(id), admin));
    }

    @PostMapping("/usuarios/{id}/bloqueo")
    public String bloqueo(@PathVariable Long id, @RequestParam boolean bloquear, Authentication auth, RedirectAttributes redirect) {
        return accion(redirect, "/admin/usuarios/" + id, bloquear ? "Cuenta bloqueada" : "Cuenta desbloqueada",
                () -> adminService.cambiarBloqueo(yo(auth), adminService.usuario(id), bloquear));
    }

    @PostMapping("/usuarios/{id}/recuperacion")
    public String enviarRecuperacion(@PathVariable Long id, RedirectAttributes redirect) {
        Usuario u = adminService.usuario(id);
        recuperacionService.solicitar(u.getEmail());
        redirect.addFlashAttribute("aviso", "Enlace para cambiar la contraseña enviado a " + u.getEmail());
        return "redirect:/admin/usuarios/" + id;
    }

    @PostMapping("/usuarios/{id}/eliminar")
    public String eliminarUsuario(@PathVariable Long id, @RequestParam(defaultValue = "") String confirmacion,
                                  Authentication auth, RedirectAttributes redirect) {
        if (!"ELIMINAR".equalsIgnoreCase(confirmacion.trim())) {
            redirect.addFlashAttribute("error", "Escribe ELIMINAR para confirmar");
            return "redirect:/admin/usuarios/" + id;
        }
        try {
            Usuario u = adminService.usuario(id);
            adminService.eliminar(yo(auth), u);
            redirect.addFlashAttribute("aviso", "Cuenta " + u.getEmail() + " eliminada");
            return "redirect:/admin/usuarios";
        } catch (ErrorUsuario e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/usuarios/" + id;
        }
    }

    // ---------- Rutas ----------

    @GetMapping("/rutas")
    public String rutas(@RequestParam(defaultValue = "") String q, Model model) {
        String filtro = q.trim().toLowerCase();
        List<Ruta> lista = rutaRepository.findAllByOrderByFechaDescHoraInicioDesc().stream()
                .filter(r -> filtro.isEmpty()
                        || r.getNombre().toLowerCase().contains(filtro)
                        || r.getUsuario().getEmail().toLowerCase().contains(filtro))
                .toList();
        model.addAttribute("rutas", lista);
        model.addAttribute("q", q);
        return "admin/rutas";
    }

    @GetMapping("/rutas/{id}")
    public String ruta(@PathVariable Long id, Model model) {
        Ruta ruta = ruta(id);
        model.addAttribute("ruta", ruta);
        model.addAttribute("fotos", rutaService.fotos(ruta));
        return "admin/ruta";
    }

    @PostMapping("/rutas/{id}/editar")
    public String editarRuta(@PathVariable Long id, @RequestParam(defaultValue = "") String nombre,
                             @RequestParam(defaultValue = "") String descripcion, RedirectAttributes redirect) {
        return accion(redirect, "/admin/rutas/" + id, "Ruta actualizada", () -> {
            Ruta ruta = ruta(id);
            if (nombre.isBlank() || nombre.trim().length() > 100) throw ErrorUsuario.datos("El nombre es obligatorio (máximo 100 caracteres)");
            if (descripcion.trim().length() > 255) throw ErrorUsuario.datos("La descripción no puede pasar de 255 caracteres");
            ruta.setNombre(nombre.trim());
            ruta.setDescripcion(descripcion.trim());
            rutaRepository.save(ruta);
        });
    }

    @PostMapping("/rutas/{id}/fotos/{fotoId}/eliminar")
    public String borrarFotoRuta(@PathVariable Long id, @PathVariable Long fotoId, RedirectAttributes redirect) {
        return accion(redirect, "/admin/rutas/" + id, "Foto eliminada", () -> rutaService.borrarFoto(ruta(id), fotoId));
    }

    @PostMapping("/rutas/{id}/eliminar")
    public String eliminarRuta(@PathVariable Long id, RedirectAttributes redirect) {
        Ruta ruta = ruta(id);
        rutaService.borrar(ruta);
        redirect.addFlashAttribute("aviso", "Ruta «" + ruta.getNombre() + "» eliminada");
        return "redirect:/admin/rutas";
    }

    // ---------- Dispositivos ----------

    @GetMapping("/dispositivos")
    public String dispositivos(Model model) {
        model.addAttribute("dispositivos", dispositivoService.todos());
        return "admin/dispositivos";
    }

    @PostMapping("/dispositivos")
    public String altaDispositivo(@RequestParam(defaultValue = "") String serie, @RequestParam(defaultValue = "") String pin,
                                  @RequestParam(defaultValue = "") String notas, RedirectAttributes redirect) {
        return accion(redirect, "/admin/dispositivos", "Dispositivo Trackify-" + Dispositivo.normalizarSerie(serie) + " dado de alta",
                () -> dispositivoService.alta(serie, pin, notas));
    }

    @PostMapping("/dispositivos/{id}/pin")
    public String cambiarPin(@PathVariable Long id, @RequestParam(defaultValue = "") String pin, RedirectAttributes redirect) {
        return accion(redirect, "/admin/dispositivos", "PIN actualizado",
                () -> dispositivoService.cambiarPin(dispositivoService.porId(id), pin));
    }

    @PostMapping("/dispositivos/{id}/liberar")
    public String liberar(@PathVariable Long id, RedirectAttributes redirect) {
        return accion(redirect, "/admin/dispositivos", "Dispositivo desvinculado: ya puede vincularlo otra persona",
                () -> dispositivoService.liberar(dispositivoService.porId(id)));
    }

    @PostMapping("/dispositivos/{id}/eliminar")
    public String eliminarDispositivo(@PathVariable Long id, RedirectAttributes redirect) {
        return accion(redirect, "/admin/dispositivos", "Dispositivo eliminado",
                () -> dispositivoService.borrar(dispositivoService.porId(id)));
    }

    // ---------- Utilidades ----------

    private Usuario yo(Authentication auth) {
        Usuario u = usuarioService.usuarioActual(auth);
        if (u == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return u;
    }

    private Ruta ruta(Long id) {
        return rutaRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    /** Ejecuta la acción y vuelve a la página con el aviso de éxito o el mensaje de error. */
    private String accion(RedirectAttributes redirect, String volver, String exito, Runnable accion) {
        try {
            accion.run();
            redirect.addFlashAttribute("aviso", exito);
        } catch (ErrorUsuario e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:" + volver;
    }
}

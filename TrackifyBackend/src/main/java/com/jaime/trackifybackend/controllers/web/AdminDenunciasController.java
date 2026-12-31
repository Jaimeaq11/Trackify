package com.jaime.trackifybackend.controllers.web;

import com.jaime.trackifybackend.comunidad.DenunciaService;
import com.jaime.trackifybackend.comunidad.modelos.Denuncia;
import com.jaime.trackifybackend.comunidad.repositorios.PublicacionRepository;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import com.jaime.trackifybackend.services.AdminService;
import com.jaime.trackifybackend.services.ErrorUsuario;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/** Pestaña Denuncias de /admin: aquí se decide qué se hace con cada una. */
@Controller
@RequestMapping("/admin")
public class AdminDenunciasController {

    /** rutaId va vacío si es de una cuenta o la publicación ya no está; hayCuenta, si se puede abrir su ficha. */
    public record Fila(Denuncia denuncia, Long rutaId, boolean hayCuenta) {
    }

    private final DenunciaService denuncias;
    private final PublicacionRepository publicaciones;
    private final UsuarioRepository usuarios;
    private final AdminService adminService;

    public AdminDenunciasController(DenunciaService denuncias, PublicacionRepository publicaciones,
                                    UsuarioRepository usuarios, AdminService adminService) {
        this.denuncias = denuncias;
        this.publicaciones = publicaciones;
        this.usuarios = usuarios;
        this.adminService = adminService;
    }

    @GetMapping("/denuncias")
    public String lista(Model model) {
        List<Fila> filas = denuncias.pendientes().stream().map(d -> new Fila(d,
                d.getPublicacionId() == null ? null
                        : publicaciones.findById(d.getPublicacionId()).map(p -> p.getRuta().getId()).orElse(null),
                usuarios.existsById(d.getDenunciadoId()))).toList();
        model.addAttribute("filas", filas);
        return "admin/denuncias";
    }

    @PostMapping("/denuncias/{id}/retirar")
    public String retirar(@PathVariable Long id, RedirectAttributes redirect) {
        return accion(redirect, "/admin/denuncias", "Publicación retirada", () -> denuncias.retirar(id));
    }

    @PostMapping("/denuncias/{id}/suspender")
    public String suspender(@PathVariable Long id, RedirectAttributes redirect) {
        return accion(redirect, "/admin/denuncias", "Suspendido en la comunidad", () -> denuncias.suspender(id));
    }

    @PostMapping("/denuncias/{id}/desestimar")
    public String desestimar(@PathVariable Long id, RedirectAttributes redirect) {
        return accion(redirect, "/admin/denuncias", "Denuncia desestimada", () -> denuncias.desestimar(id));
    }

    @PostMapping("/usuarios/{id}/readmitir")
    public String readmitir(@PathVariable Long id, RedirectAttributes redirect) {
        return accion(redirect, "/admin/usuarios/" + id, "Ya puede volver a la comunidad",
                () -> denuncias.readmitir(adminService.usuario(id)));
    }

    private static String accion(RedirectAttributes redirect, String volver, String exito, Runnable accion) {
        try {
            accion.run();
            redirect.addFlashAttribute("aviso", exito);
        } catch (ErrorUsuario e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:" + volver;
    }
}

package com.jaime.trackifybackend.controllers.web;

import com.jaime.trackifybackend.DTO.MotoDTO;
import com.jaime.trackifybackend.models.Moto;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.RutaRepository;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import com.jaime.trackifybackend.services.DispositivoService;
import com.jaime.trackifybackend.services.ErrorUsuario;
import com.jaime.trackifybackend.services.MotoService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;

/** "Mis motos" en la web: garaje, ficha de cada moto con sus estadísticas y su dispositivo Trackify. */
@Controller
@RequestMapping("/motos")
public class MotosController {

    private final DetallesUsuarioService usuarioService;
    private final MotoService motoService;
    private final DispositivoService dispositivoService;
    private final RutaRepository rutaRepository;

    public MotosController(DetallesUsuarioService usuarioService, MotoService motoService,
                           DispositivoService dispositivoService, RutaRepository rutaRepository) {
        this.usuarioService = usuarioService;
        this.motoService = motoService;
        this.dispositivoService = dispositivoService;
        this.rutaRepository = rutaRepository;
    }

    @GetMapping
    public String motos(Authentication auth, Model model) {
        Usuario usuario = usuario(auth);
        model.addAttribute("motos", motoService.deUsuario(usuario));
        model.addAttribute("dispositivos", dispositivoService.deUsuario(usuario));
        return "app/motos";
    }

    @GetMapping("/nueva")
    public String nueva(Authentication auth, Model model) {
        usuario(auth);
        model.addAttribute("form", new MotoDTO());
        model.addAttribute("nueva", true);
        return "app/moto-form";
    }

    @PostMapping("/nueva")
    public String crear(@ModelAttribute("form") MotoDTO form, Authentication auth, Model model, RedirectAttributes redirect) {
        try {
            Moto moto = motoService.crear(usuario(auth), form);
            redirect.addFlashAttribute("aviso", "Moto añadida a tu garaje");
            return "redirect:/motos/" + moto.getId();
        } catch (ErrorUsuario e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("nueva", true);
            return "app/moto-form";
        }
    }

    @GetMapping("/{id}")
    public String detalle(@PathVariable Long id, Authentication auth, Model model) {
        Moto moto = moto(id, auth);
        model.addAttribute("moto", moto);
        model.addAttribute("stats", motoService.estadisticas(moto));
        model.addAttribute("rutas", rutaRepository.findByMotoOrderByFechaDescHoraInicioDesc(moto));
        return "app/moto";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Authentication auth, Model model) {
        Moto moto = moto(id, auth);
        MotoDTO form = new MotoDTO();
        form.setMarca(moto.getMarca());
        form.setModelo(moto.getModelo());
        form.setApodo(moto.getApodo());
        form.setAnio(moto.getAnio());
        form.setCilindrada(moto.getCilindrada() == 0 ? null : moto.getCilindrada());
        form.setColor(moto.getColor());
        form.setPotencia(moto.getPotencia() == 0 ? null : moto.getPotencia());
        model.addAttribute("form", form);
        model.addAttribute("moto", moto);
        model.addAttribute("nueva", false);
        return "app/moto-form";
    }

    @PostMapping("/{id}/editar")
    public String guardar(@PathVariable Long id, @ModelAttribute("form") MotoDTO form, Authentication auth,
                          Model model, RedirectAttributes redirect) {
        Moto moto = moto(id, auth);
        try {
            motoService.editar(moto, form);
            redirect.addFlashAttribute("aviso", "Moto actualizada");
            return "redirect:/motos/" + id;
        } catch (ErrorUsuario e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("moto", moto);
            model.addAttribute("nueva", false);
            return "app/moto-form";
        }
    }

    @PostMapping("/{id}/foto")
    public String foto(@PathVariable Long id, @RequestParam(required = false) MultipartFile foto,
                       Authentication auth, RedirectAttributes redirect) {
        Moto moto = moto(id, auth);
        try {
            motoService.ponerFoto(moto, foto);
            redirect.addFlashAttribute("aviso", "Foto actualizada");
        } catch (ErrorUsuario e) {
            redirect.addFlashAttribute("error", e.getMessage());
        } catch (IOException e) {
            redirect.addFlashAttribute("error", "No se pudo guardar la foto. Inténtalo de nuevo.");
        }
        return "redirect:/motos/" + id;
    }

    @PostMapping("/{id}/foto/quitar")
    public String quitarFoto(@PathVariable Long id, Authentication auth, RedirectAttributes redirect) {
        motoService.quitarFoto(moto(id, auth));
        redirect.addFlashAttribute("aviso", "Foto quitada");
        return "redirect:/motos/" + id;
    }

    @PostMapping("/{id}/eliminar")
    public String eliminar(@PathVariable Long id, Authentication auth, RedirectAttributes redirect) {
        Moto moto = moto(id, auth);
        motoService.borrar(moto);
        redirect.addFlashAttribute("aviso", moto.getNombreVisible() + " eliminada. Sus rutas se conservan.");
        return "redirect:/motos";
    }

    @PostMapping("/{id}/dispositivo")
    public String vincular(@PathVariable Long id, @RequestParam(defaultValue = "") String serie,
                           @RequestParam(defaultValue = "") String pin, Authentication auth, RedirectAttributes redirect) {
        Usuario usuario = usuario(auth);
        Moto moto = motoService.deUsuario(id, usuario);
        try {
            dispositivoService.vincular(usuario, serie, pin, moto);
            redirect.addFlashAttribute("aviso", "Dispositivo vinculado a " + moto.getNombreVisible());
        } catch (ErrorUsuario e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/motos/" + id;
    }

    @PostMapping("/{id}/dispositivo/desvincular")
    public String desvincular(@PathVariable Long id, Authentication auth, RedirectAttributes redirect) {
        Usuario usuario = usuario(auth);
        Moto moto = motoService.deUsuario(id, usuario);
        if (moto.getDispositivoSerie() != null) {
            dispositivoService.desvincular(usuario, moto.getDispositivoSerie());
            redirect.addFlashAttribute("aviso", "Dispositivo desvinculado. Ya puede usarlo otra persona.");
        }
        return "redirect:/motos/" + id;
    }

    private Usuario usuario(Authentication auth) {
        Usuario u = usuarioService.usuarioActual(auth);
        if (u == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return u;
    }

    private Moto moto(Long id, Authentication auth) {
        try {
            return motoService.deUsuario(id, usuario(auth));
        } catch (ErrorUsuario e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Moto no encontrada");
        }
    }
}

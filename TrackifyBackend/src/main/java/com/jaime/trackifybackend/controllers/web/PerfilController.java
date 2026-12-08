package com.jaime.trackifybackend.controllers.web;

import com.jaime.trackifybackend.DTO.Estadisticas;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.RutaRepository;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import com.jaime.trackifybackend.services.ISubirArchivosService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.Cookie;
import java.io.IOException;
import java.util.List;

/** Perfil del piloto: ver, editar (con foto), bienvenida tras registrarse y eliminar cuenta. */
@Controller
public class PerfilController {

    /** Mismos países que el onboarding de la app Android. */
    public static final List<String> PAISES = List.of(
            "España", "México", "Argentina", "Colombia", "Chile",
            "Perú", "Portugal", "Francia", "Italia", "Alemania",
            "Reino Unido", "Estados Unidos", "Otro"
    );
    private static final String PREFIJO_FOTO_LOCAL = "/imagenes/perfiles/";
    private static final long FOTO_MAX_BYTES = 5L * 1024 * 1024;

    private final DetallesUsuarioService usuarioService;
    private final RutaRepository rutaRepository;
    private final ISubirArchivosService subirArchivosService;

    public PerfilController(DetallesUsuarioService usuarioService, RutaRepository rutaRepository,
                            ISubirArchivosService subirArchivosService) {
        this.usuarioService = usuarioService;
        this.rutaRepository = rutaRepository;
        this.subirArchivosService = subirArchivosService;
    }

    @GetMapping("/perfil")
    public String perfil(Authentication auth, Model model) {
        Usuario usuario = usuarioObligatorio(auth);
        model.addAttribute("stats", Estadisticas.de(rutaRepository.findByUsuarioOrderByFechaDescHoraInicioDesc(usuario)));
        return "app/perfil";
    }

    @GetMapping("/perfil/editar")
    public String editar(Authentication auth, Model model) {
        usuarioObligatorio(auth);
        model.addAttribute("paises", PAISES);
        return "app/perfil-editar";
    }

    @PostMapping("/perfil/editar")
    public String guardar(@RequestParam(defaultValue = "") String nombre,
                          @RequestParam(defaultValue = "") String pais,
                          @RequestParam(defaultValue = "") String biografia,
                          @RequestParam(required = false) MultipartFile foto,
                          @RequestParam(defaultValue = "false") boolean quitarFoto,
                          @RequestParam(defaultValue = "false") boolean bienvenida,
                          Authentication auth, Model model, RedirectAttributes redirect) {
        Usuario usuario = usuarioObligatorio(auth);
        String vista = bienvenida ? "app/bienvenida" : "app/perfil-editar";
        model.addAttribute("paises", PAISES);

        String error = null;
        if (nombre.trim().isEmpty()) error = "Escribe tu nombre";
        else if (nombre.trim().length() > 60) error = "El nombre no puede pasar de 60 caracteres";
        else if (biografia.trim().length() > 250) error = "La biografía no puede pasar de 250 caracteres";
        else if (!pais.isBlank() && !PAISES.contains(pais)) error = "Elige un país de la lista";
        else if (foto != null && !foto.isEmpty()) {
            if (foto.getContentType() == null || !foto.getContentType().startsWith("image/")) error = "La foto tiene que ser una imagen";
            else if (foto.getSize() > FOTO_MAX_BYTES) error = "La foto no puede pesar más de 5 MB";
        }
        if (error != null) {
            model.addAttribute("error", error);
            return vista;
        }

        usuario.setNombre(nombre.trim());
        usuario.setPais(pais.trim());
        usuario.setBiografia(biografia.trim());

        if (foto != null && !foto.isEmpty()) {
            try {
                String archivo = subirArchivosService.copiar(foto);
                borrarFotoLocal(usuario.getFotoURL());
                usuario.setFotoURL(PREFIJO_FOTO_LOCAL + archivo);
            } catch (IOException e) {
                model.addAttribute("error", "No se pudo guardar la foto. Inténtalo de nuevo.");
                return vista;
            }
        } else if (quitarFoto) {
            borrarFotoLocal(usuario.getFotoURL());
            usuario.setFotoURL("");
        }

        usuario.setOnboardingCompletado(true);
        usuarioService.actualizar(usuario);

        if (bienvenida) return "redirect:/panel";
        redirect.addFlashAttribute("aviso", "Perfil actualizado");
        return "redirect:/perfil";
    }

    // ---------- Bienvenida (onboarding tras registrarse) ----------

    @GetMapping("/bienvenida")
    public String bienvenida(Authentication auth, Model model) {
        Usuario usuario = usuarioObligatorio(auth);
        if (usuario.isOnboardingCompletado()) return "redirect:/panel";
        model.addAttribute("paises", PAISES);
        return "app/bienvenida";
    }

    @PostMapping("/bienvenida/saltar")
    public String saltarBienvenida(Authentication auth) {
        Usuario usuario = usuarioObligatorio(auth);
        usuario.setOnboardingCompletado(true);
        usuarioService.actualizar(usuario);
        return "redirect:/panel";
    }

    // ---------- Eliminar cuenta ----------

    @PostMapping("/perfil/eliminar")
    @Transactional
    public String eliminarCuenta(@RequestParam(defaultValue = "") String confirmacion,
                                 Authentication auth,
                                 HttpServletRequest request, HttpServletResponse response,
                                 RedirectAttributes redirect) {
        Usuario usuario = usuarioObligatorio(auth);
        if (!"ELIMINAR".equalsIgnoreCase(confirmacion.trim())) {
            redirect.addFlashAttribute("error", "Escribe ELIMINAR para confirmar");
            return "redirect:/perfil";
        }

        borrarFotoLocal(usuario.getFotoURL());
        usuarioService.eliminar(usuario); // en cascada: rutas y todos sus puntos

        new SecurityContextLogoutHandler().logout(request, response, auth);
        Cookie recordarme = new Cookie("remember-me", "");
        recordarme.setMaxAge(0);
        recordarme.setPath("/");
        response.addCookie(recordarme);
        return "redirect:/login?eliminada";
    }

    // ---------- Utilidades ----------

    private Usuario usuarioObligatorio(Authentication auth) {
        Usuario usuario = usuarioService.usuarioActual(auth);
        if (usuario == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return usuario;
    }

    /** Borra del disco la foto anterior si era una subida desde la web. */
    private void borrarFotoLocal(String fotoURL) {
        if (fotoURL != null && fotoURL.startsWith(PREFIJO_FOTO_LOCAL)) {
            subirArchivosService.borrar(fotoURL.substring(PREFIJO_FOTO_LOCAL.length()));
        }
    }
}

package com.jaime.eltumbometro.controllers;

import com.jaime.eltumbometro.DTO.RegistroUsuarioDTO;
import com.jaime.eltumbometro.models.Usuario;
import com.jaime.eltumbometro.services.DetallesUsuarioService;
import com.jaime.eltumbometro.services.ISubirArchivosService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;
import java.util.Collections;
import java.util.Map;

@Controller
public class AuthController {

    @Autowired
    private DetallesUsuarioService usuarioService;

    @Autowired
    private ISubirArchivosService subirArchivosService;

    @GetMapping("/")
    public String paginaPrincipal(HttpSession session, Authentication authentication) {

        // 1. Si NO hay autenticación (nadie se ha logueado), mostramos la landing
        if (authentication == null || !authentication.isAuthenticated()) {
            return "landing";
        }

        // 2. Si SÍ hay autenticación, pero la sesión 'usuarioLogueado' está vacía, la llenamos
        if (session.getAttribute("usuarioLogueado") == null) {

            Usuario usuario;

            // CASO A: Vienes de Google (OAuth2)
            if (authentication.getPrincipal() instanceof OAuth2User oauthUser) {
                usuario = usuarioService.procesarLoginGoogle(
                        oauthUser.getAttribute("email"),
                        oauthUser.getAttribute("name"),
                        oauthUser.getAttribute("picture")
                );
            }
            // CASO B: Vienes del Formulario Manual
            else {
                String email = authentication.getName(); // Spring Security guarda el email aquí
                usuario = usuarioService.buscarUsuarioPorEmail(email);
            }

            session.setAttribute("usuarioLogueado", usuario);
        }

        // 3. Si ya tenemos sesión (o la acabamos de crear), vamos al panel
        if (session.getAttribute("usuarioLogueado") != null) {
            return "panel";
        }

        return "landing"; // Fallback por si acaso
    }

    @GetMapping("/login")
    public String mostrarFormularioLogin(Model model) {
        model.addAttribute("usuario", new Usuario());
        return "login";
    }

    @GetMapping("/registrar")
    public String mostrarFormularioRegistro(Model model) {
        model.addAttribute("usuarioDTO", new RegistroUsuarioDTO());
        return "registro";
    }

    @PostMapping("/registrar")
    public String registroUsuario(@Valid @ModelAttribute("usuarioDTO") RegistroUsuarioDTO dto,
                                  BindingResult result,
                                  Model model) {


        if (!dto.getContrasenia().equals(dto.getConfirmarContrasenia())) {
            result.rejectValue("confirmarContrasenia", null, "Las contraseñas no coinciden");
        }

        if (usuarioService.existeEmail(dto.getEmail())) {
            result.rejectValue("email", null, "Este correo ya está registrado");
        }

        if (result.hasErrors()) {
            return "registro";
        }

        // Convertimos el DTO (papel sucio) a la Entidad (BBDD)
        Usuario nuevoUsuario = new Usuario();
        nuevoUsuario.setNombre(dto.getNombre());
        nuevoUsuario.setEmail(dto.getEmail());
        nuevoUsuario.setContrasenia(dto.getContrasenia()); // Aquí tu servicio debería encriptarla

        if (dto.getFoto() != null && !dto.getFoto().isEmpty()) {
            try {
                String nombreArchivo = subirArchivosService.copiar(dto.getFoto());
                nuevoUsuario.setFotoURL("/imagenes/perfiles/" + nombreArchivo); // Ojo a la ruta donde guardes
            } catch (IOException e) {
                nuevoUsuario.setFotoURL("/imagenes/perfiles/sin_foto.jpg");
            }
        } else {
            nuevoUsuario.setFotoURL("/imagenes/perfiles/sin_foto.jpg");
        }

        usuarioService.guardarUsuario(nuevoUsuario);

        return "redirect:/login?registrado";
    }

    @GetMapping("/api/check-email")
    public ResponseEntity<Map<String, Boolean>> comprobarEmail(@RequestParam String email) {
        // Devuelve un JSON simple: { "existe": true } o { "existe": false }
        boolean existe = usuarioService.existeEmail(email);
        return ResponseEntity.ok(Collections.singletonMap("existe", existe));
    }
}
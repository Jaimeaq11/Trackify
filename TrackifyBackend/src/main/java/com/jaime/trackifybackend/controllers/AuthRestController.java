package com.jaime.trackifybackend.controllers;

import com.jaime.trackifybackend.DTO.AuthResponseDTO;
import com.jaime.trackifybackend.DTO.GoogleLoginRequestDTO;
import com.jaime.trackifybackend.DTO.LoginRequestDTO;
import com.jaime.trackifybackend.DTO.RegistroMovilDTO;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.services.DetallesUsuarioService;
import com.jaime.trackifybackend.services.JWTService;
import com.jaime.trackifybackend.services.VerificacionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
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

    @Autowired
    private VerificacionService verificacionService;

    // Client ID web de Google (el mismo del login web, variable de entorno CLIENT_ID)
    @Value("${spring.security.oauth2.client.registration.google.client-id}")
    private String googleClientId;

    // El mismo correo que sale en /privacidad
    @Value("${app.contacto:}")
    private String contacto;

    private String mensajeBloqueada() {
        return "Tu cuenta está bloqueada. Si crees que es un error, escríbenos" + (contacto.isBlank() ? "." : " a " + contacto + ".");
    }

    private JwtDecoder googleDecoder;

    // Verifica la firma del ID token con las claves públicas de Google,
    // la caducidad, el emisor y que vaya dirigido a nuestro Client ID
    private JwtDecoder getGoogleDecoder() {
        if (googleDecoder == null) {
            NimbusJwtDecoder decoder = NimbusJwtDecoder
                    .withJwkSetUri("https://www.googleapis.com/oauth2/v3/certs")
                    .build();
            OAuth2TokenValidator<Jwt> emisor = new JwtClaimValidator<String>("iss",
                    iss -> "https://accounts.google.com".equals(iss) || "accounts.google.com".equals(iss));
            OAuth2TokenValidator<Jwt> audiencia = new JwtClaimValidator<List<String>>("aud",
                    aud -> aud != null && aud.contains(googleClientId));
            decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    JwtValidators.createDefault(), emisor, audiencia));
            googleDecoder = decoder;
        }
        return googleDecoder;
    }

    @PostMapping("/google")
    public ResponseEntity<?> loginGoogle(@RequestBody GoogleLoginRequestDTO request) {
        if (request.getIdToken() == null || request.getIdToken().isBlank()) {
            return ResponseEntity.badRequest().body("Falta el token de Google");
        }

        Jwt jwt;
        try {
            jwt = getGoogleDecoder().decode(request.getIdToken());
        } catch (JwtException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("No se pudo verificar la cuenta de Google");
        }

        String email = jwt.getClaimAsString("email");
        if (email == null || !Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified"))) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("La cuenta de Google no tiene un correo verificado");
        }

        // Busca o crea el usuario (mismo método que el login web con Google)
        Usuario usuario = usuarioService.procesarLoginGoogle(
                email,
                jwt.getClaimAsString("name"),
                jwt.getClaimAsString("picture")
        );

        if (usuario.isBloqueado()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(mensajeBloqueada());
        }

        String token = jwtService.generarToken(usuario.getEmail(), usuario.getVersionSesion());
        return ResponseEntity.ok(new AuthResponseDTO(
                token,
                usuario.getNombre(),
                usuario.getEmail(),
                usuario.getPais(),
                usuario.getBiografia(),
                usuario.getFotoURL(),
                usuario.isOnboardingCompletado()
        ));
    }

    @PostMapping("/login")
    public ResponseEntity<?> loginMovil(@RequestBody LoginRequestDTO request) {
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getEmail(), request.getContrasenia())
            );

            Usuario usuario = usuarioService.buscarUsuarioPorEmail(request.getEmail());
            String token = jwtService.generarToken(usuario.getEmail(), usuario.getVersionSesion());

            return ResponseEntity.ok(new AuthResponseDTO(
                    token,
                    usuario.getNombre(),
                    usuario.getEmail(),
                    usuario.getPais(),
                    usuario.getBiografia(),
                    usuario.getFotoURL(),
                    usuario.isOnboardingCompletado()
            ));

        } catch (LockedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(MENSAJE_SIN_VERIFICAR);
        } catch (DisabledException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(mensajeBloqueada());
        } catch (AuthenticationException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Correo o contraseña incorrectos");
        }
    }

    /** Mensaje del 403 de cuenta sin verificar: la app lo reconoce por empezar por "Verifica". */
    public static final String MENSAJE_SIN_VERIFICAR =
            "Verifica tu correo antes de entrar: pulsa el enlace que te enviamos al registrarte.";

    /**
     * Registro con correo: la cuenta nace sin verificar, así que no se devuelve token.
     * La app enseña "revisa tu correo" y el usuario entra cuando haya pulsado el enlace.
     */
    @PostMapping("/registro")
    public ResponseEntity<?> registrarMovil(@RequestBody RegistroMovilDTO dto) {
        if (dto.getEmail() == null || dto.getEmail().isBlank()) {
            return ResponseEntity.badRequest().body("El correo es obligatorio");
        }
        if (dto.getContrasenia() == null || dto.getContrasenia().length() < 6) {
            return ResponseEntity.badRequest().body("La contraseña debe tener al menos 6 caracteres");
        }
        String email = dto.getEmail().trim();
        if (verificacionService.emailOcupado(email)) {
            return ResponseEntity.badRequest().body("Este correo ya está registrado");
        }

        verificacionService.registrar(dto.getNombre(), email, dto.getContrasenia());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("email", email, "verificacionPendiente", true));
    }

    /**
     * La app abre el enlace del correo (App Links) y manda aquí su token: se verifica la cuenta
     * y se devuelve la sesión (JWT), así el usuario entra sin escribir la contraseña.
     */
    @PostMapping("/verificar")
    public ResponseEntity<?> verificarDesdeApp(@RequestBody Map<String, String> cuerpo) {
        Usuario usuario = verificacionService.verificar(cuerpo.get("token")).orElse(null);
        if (usuario == null) {
            return ResponseEntity.badRequest().body("Este enlace ya no vale: ha caducado o ya se usó. Pide otro desde el inicio de sesión.");
        }
        return ResponseEntity.ok(new AuthResponseDTO(
                jwtService.generarToken(usuario.getEmail(), usuario.getVersionSesion()),
                usuario.getNombre(),
                usuario.getEmail(),
                usuario.getPais(),
                usuario.getBiografia(),
                usuario.getFotoURL(),
                usuario.isOnboardingCompletado()
        ));
    }

    /** Reenvía el enlace de verificación. Responde siempre igual, exista o no el correo. */
    @PostMapping("/reenviar-verificacion")
    public ResponseEntity<?> reenviarVerificacion(@RequestBody Map<String, String> cuerpo) {
        verificacionService.reenviar(cuerpo.get("email"));
        return ResponseEntity.ok(Map.of("mensaje", "Si la cuenta está pendiente de verificar, te llegará un enlace nuevo."));
    }
}

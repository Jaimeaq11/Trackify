package com.jaime.trackifybackend.services;

import com.jaime.trackifybackend.models.TokenRecuperacion;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.TokenRecuperacionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * "He olvidado mi contraseña": genera un enlace de un solo uso que caduca en 30 minutos
 * y lo manda por correo. La respuesta al usuario es siempre la misma exista o no el correo,
 * así nadie puede averiguar qué correos están registrados.
 */
@Service
public class RecuperacionService {

    public static final int MINUTOS_VALIDEZ = 30;
    private static final int MAX_POR_HORA = 3;

    private final TokenRecuperacionRepository tokenRepository;
    private final DetallesUsuarioService usuarioService;
    private final CorreoService correoService;
    private final String urlPublica;
    private final SecureRandom aleatorio = new SecureRandom();

    public RecuperacionService(TokenRecuperacionRepository tokenRepository, DetallesUsuarioService usuarioService,
                               CorreoService correoService, @Value("${app.url-publica}") String urlPublica) {
        this.tokenRepository = tokenRepository;
        this.usuarioService = usuarioService;
        this.correoService = correoService;
        this.urlPublica = urlPublica.endsWith("/") ? urlPublica.substring(0, urlPublica.length() - 1) : urlPublica;
    }

    /** Crea el enlace y lo envía. Si el correo no existe, está bloqueado o ha pedido demasiados, no hace nada. */
    @Transactional
    public void solicitar(String email) {
        if (email == null || email.isBlank()) return;
        Usuario usuario = usuarioService.buscarUsuarioPorEmail(email.trim().toLowerCase());
        if (usuario == null) usuario = usuarioService.buscarUsuarioPorEmail(email.trim());
        if (usuario == null || usuario.isBloqueado()) return;

        // Freno contra el spam: como mucho 3 enlaces por hora
        LocalDateTime haceUnaHora = LocalDateTime.now().minusHours(1);
        long recientes = tokenRepository.countByUsuarioAndCaducaAfter(usuario, haceUnaHora.plusMinutes(MINUTOS_VALIDEZ));
        if (recientes >= MAX_POR_HORA) return;

        tokenRepository.invalidarDeUsuario(usuario);

        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        TokenRecuperacion t = new TokenRecuperacion();
        t.setTokenHash(hash(token));
        t.setCaduca(LocalDateTime.now().plusMinutes(MINUTOS_VALIDEZ));
        t.setUsuario(usuario);
        tokenRepository.save(t);

        correoService.enviarRecuperacion(usuario.getEmail(), usuario.getNombre(),
                urlPublica + "/restablecer?token=" + token);
    }

    /** El token si existe y sigue valiendo. */
    @Transactional(readOnly = true)
    public Optional<TokenRecuperacion> validar(String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        return tokenRepository.findByTokenHash(hash(token)).filter(TokenRecuperacion::esValido);
    }

    /** Cambia la contraseña y gasta el enlace. Devuelve false si el enlace ya no vale. */
    @Transactional
    public boolean restablecer(String token, String nueva) {
        Optional<TokenRecuperacion> encontrado = validar(token);
        if (encontrado.isEmpty()) return false;
        Usuario usuario = encontrado.get().getUsuario();
        usuario.setVerificado(true); // el enlace llegó a su correo: queda demostrado que es suyo
        usuarioService.cambiarContrasenia(usuario, nueva);
        tokenRepository.invalidarDeUsuario(usuario);
        return true;
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

package com.jaime.trackifybackend.services;

import com.jaime.trackifybackend.models.TokenVerificacion;
import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.TokenVerificacionRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;

/**
 * Registro con correo y contraseña: la cuenta nace sin verificar y no puede entrar
 * hasta que se pulse el enlace que llega al correo (24 h, un solo uso).
 * Así nadie se da de alta con un correo inventado o con el de otra persona.
 */
@Service
public class VerificacionService {

    public static final int HORAS_VALIDEZ = 24;
    private static final int MAX_POR_HORA = 3;

    private final TokenVerificacionRepository tokenRepository;
    private final DetallesUsuarioService usuarioService;
    private final CorreoService correoService;
    private final String urlPublica;
    private final SecureRandom aleatorio = new SecureRandom();

    public VerificacionService(TokenVerificacionRepository tokenRepository, DetallesUsuarioService usuarioService,
                               CorreoService correoService, @Value("${app.url-publica}") String urlPublica) {
        this.tokenRepository = tokenRepository;
        this.usuarioService = usuarioService;
        this.correoService = correoService;
        this.urlPublica = urlPublica.endsWith("/") ? urlPublica.substring(0, urlPublica.length() - 1) : urlPublica;
    }

    /** ¿Hay ya una cuenta verificada con este correo? (una sin verificar no cuenta: se puede sustituir) */
    public boolean emailOcupado(String email) {
        Usuario existente = usuarioService.buscarUsuarioPorEmail(email);
        return existente != null && existente.isVerificado();
    }

    /**
     * Crea la cuenta sin verificar y manda el enlace. Si ya había una cuenta sin verificar
     * con ese correo (alguien se registró con un correo ajeno), se borra y se sustituye.
     */
    @Transactional
    public Usuario registrar(String nombre, String email, String contrasenia) {
        Usuario anterior = usuarioService.buscarUsuarioPorEmail(email);
        if (anterior != null) {
            if (anterior.isVerificado()) throw new IllegalStateException("Ya hay una cuenta con este correo");
            usuarioService.eliminar(anterior);
        }

        Usuario nuevo = new Usuario();
        nuevo.setNombre(nombre == null ? "" : nombre.trim());
        nuevo.setEmail(email);
        nuevo.setContrasenia(contrasenia);
        nuevo.setFotoURL("");
        nuevo.setOnboardingCompletado(false);
        nuevo.setVerificado(false);
        usuarioService.guardarUsuario(nuevo);

        enviarEnlace(nuevo);
        return nuevo;
    }

    /** Vuelve a mandar el enlace. Si el correo no existe, ya está verificado o está bloqueado, no hace nada. */
    @Transactional
    public void reenviar(String email) {
        if (email == null || email.isBlank()) return;
        Usuario usuario = usuarioService.buscarUsuarioPorEmail(email.trim().toLowerCase());
        if (usuario == null) usuario = usuarioService.buscarUsuarioPorEmail(email.trim());
        if (usuario == null || usuario.isVerificado() || usuario.isBloqueado()) return;
        enviarEnlace(usuario);
    }

    /**
     * Marca la cuenta como verificada y gasta el enlace. Devuelve el usuario para abrirle
     * la sesión directamente (web o app), o vacío si el enlace no vale o la cuenta está bloqueada.
     */
    @Transactional
    public Optional<Usuario> verificar(String token) {
        if (token == null || token.isBlank()) return Optional.empty();
        TokenVerificacion t = tokenRepository.findByTokenHash(RecuperacionService.hash(token))
                .filter(TokenVerificacion::esValido).orElse(null);
        if (t == null || t.getUsuario().isBloqueado()) return Optional.empty();

        Usuario usuario = t.getUsuario();
        usuario.setVerificado(true);
        usuarioService.actualizar(usuario);
        tokenRepository.invalidarDeUsuario(usuario);
        return Optional.of(usuario);
    }

    private void enviarEnlace(Usuario usuario) {
        // Freno contra el spam: como mucho 3 correos por hora
        LocalDateTime haceUnaHora = LocalDateTime.now().minusHours(1);
        long recientes = tokenRepository.countByUsuarioAndCaducaAfter(usuario, haceUnaHora.plusHours(HORAS_VALIDEZ));
        if (recientes >= MAX_POR_HORA) return;

        tokenRepository.invalidarDeUsuario(usuario);

        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        TokenVerificacion t = new TokenVerificacion();
        t.setTokenHash(RecuperacionService.hash(token));
        t.setCaduca(LocalDateTime.now().plusHours(HORAS_VALIDEZ));
        t.setUsuario(usuario);
        tokenRepository.save(t);

        correoService.enviarVerificacion(usuario.getEmail(), usuario.getNombre(),
                urlPublica + "/verificar?token=" + token);
    }
}

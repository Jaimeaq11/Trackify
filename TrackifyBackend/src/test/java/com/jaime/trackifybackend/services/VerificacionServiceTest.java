package com.jaime.trackifybackend.services;

import com.jaime.trackifybackend.models.Usuario;
import com.jaime.trackifybackend.repositories.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/** Verificación del correo al registrarse: el enlace activa la cuenta una sola vez. */
@SpringBootTest
class VerificacionServiceTest {

    @MockitoBean
    private CorreoService correoService;

    @Autowired
    private VerificacionService verificacionService;

    @Autowired
    private RecuperacionService recuperacionService;

    @Autowired
    private DetallesUsuarioService usuarioService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static String emailAleatorio() {
        return "verif-" + UUID.randomUUID() + "@test.com";
    }

    /** Token del último enlace de verificación enviado a ese correo. */
    private String ultimoToken(String email, int envios) {
        ArgumentCaptor<String> enlace = ArgumentCaptor.forClass(String.class);
        verify(correoService, times(envios)).enviarVerificacion(eq(email), any(), enlace.capture());
        String url = enlace.getValue();
        assertThat(url).startsWith("http://localhost:8080/verificar?token=");
        return url.substring(url.indexOf("token=") + 6);
    }

    @Test
    void elEnlaceActivaLaCuentaYSoloSirveUnaVez() {
        String email = emailAleatorio();
        verificacionService.registrar("Piloto", email, "secreta123");
        assertThat(usuarioRepository.findByEmail(email).orElseThrow().isVerificado()).isFalse();

        String token = ultimoToken(email, 1);
        assertThat(verificacionService.verificar(token)).get().extracting(Usuario::getEmail).isEqualTo(email);
        assertThat(usuarioRepository.findByEmail(email).orElseThrow().isVerificado()).isTrue();
        assertThat(verificacionService.verificar(token)).isEmpty();
    }

    @Test
    void unTokenInventadoNoVerificaNada() {
        assertThat(verificacionService.verificar("inventado")).isEmpty();
        assertThat(verificacionService.verificar("")).isEmpty();
    }

    @Test
    void reenviarInvalidaElEnlaceAnteriorYFrenaAlTercero() {
        String email = emailAleatorio();
        verificacionService.registrar("Piloto", email, "secreta123");
        String primero = ultimoToken(email, 1);

        verificacionService.reenviar(email);
        String segundo = ultimoToken(email, 2);
        verificacionService.reenviar(email);
        verificacionService.reenviar(email); // el cuarto en una hora ya no se manda
        verify(correoService, times(3)).enviarVerificacion(eq(email), any(), anyString());

        assertThat(verificacionService.verificar(primero)).isEmpty();
        // el segundo también quedó invalidado por el tercero; el tercero sí vale
        assertThat(verificacionService.verificar(segundo)).isEmpty();
    }

    @Test
    void noSeReenviaAUnaCuentaYaVerificadaNiAUnCorreoQueNoExiste() {
        String email = emailAleatorio();
        Usuario u = new Usuario();
        u.setEmail(email);
        u.setContrasenia("secreta123");
        usuarioService.guardarUsuario(u); // verificada por defecto

        verificacionService.reenviar(email);
        verificacionService.reenviar(emailAleatorio());
        verify(correoService, never()).enviarVerificacion(anyString(), any(), anyString());
    }

    @Test
    void unaCuentaVerificadaNoSePuedeSustituir() {
        String email = emailAleatorio();
        verificacionService.registrar("Duenio", email, "secreta123");
        verificacionService.verificar(ultimoToken(email, 1));

        assertThat(verificacionService.emailOcupado(email)).isTrue();
        assertThatThrownBy(() -> verificacionService.registrar("Intruso", email, "otra12345"))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void elLoginConGoogleVerificaYCambiaLaContraseniaQuePusoOtro() {
        String email = emailAleatorio();
        verificacionService.registrar("Intruso", email, "delintruso1");

        Usuario u = usuarioService.procesarLoginGoogle(email, "Duenio", null);
        assertThat(u.isVerificado()).isTrue();
        assertThat(passwordEncoder.matches("delintruso1",
                usuarioRepository.findByEmail(email).orElseThrow().getContrasenia())).isFalse();
    }

    @Test
    void restablecerLaContraseniaPorCorreoTambienVerifica() {
        String email = emailAleatorio();
        verificacionService.registrar("Piloto", email, "secreta123");

        recuperacionService.solicitar(email);
        ArgumentCaptor<String> enlace = ArgumentCaptor.forClass(String.class);
        verify(correoService).enviarRecuperacion(eq(email), any(), enlace.capture());
        String token = enlace.getValue().substring(enlace.getValue().indexOf("token=") + 6);

        assertThat(recuperacionService.restablecer(token, "nueva456")).isTrue();
        assertThat(usuarioRepository.findByEmail(email).orElseThrow().isVerificado()).isTrue();
    }
}

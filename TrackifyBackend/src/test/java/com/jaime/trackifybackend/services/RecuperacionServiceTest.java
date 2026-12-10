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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** Recuperar la contraseña: el enlace funciona una vez y cambia la contraseña. */
@SpringBootTest
class RecuperacionServiceTest {

    @MockitoBean
    private CorreoService correoService;

    @Autowired
    private RecuperacionService recuperacionService;

    @Autowired
    private DetallesUsuarioService usuarioService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void elEnlaceCambiaLaContraseniaYSoloSirveUnaVez() {
        String email = "olvido-" + UUID.randomUUID() + "@test.com";
        Usuario u = new Usuario();
        u.setEmail(email);
        u.setContrasenia("vieja123");
        usuarioService.guardarUsuario(u);

        recuperacionService.solicitar(email);

        ArgumentCaptor<String> enlace = ArgumentCaptor.forClass(String.class);
        verify(correoService).enviarRecuperacion(eq(email), any(), enlace.capture());
        String token = enlace.getValue().substring(enlace.getValue().indexOf("token=") + 6);

        assertThat(recuperacionService.restablecer(token, "nueva456")).isTrue();
        assertThat(passwordEncoder.matches("nueva456", usuarioRepository.findByEmail(email).orElseThrow().getContrasenia())).isTrue();
        // Segundo uso: ya no vale
        assertThat(recuperacionService.restablecer(token, "otra789")).isFalse();
    }

    @Test
    void unCorreoQueNoExisteNoEnviaNada() {
        recuperacionService.solicitar("nadie-" + UUID.randomUUID() + "@test.com");
        verify(correoService, never()).enviarRecuperacion(anyString(), any(), anyString());
    }

    @Test
    void unTokenInventadoNoVale() {
        assertThat(recuperacionService.validar("inventado")).isEmpty();
    }
}

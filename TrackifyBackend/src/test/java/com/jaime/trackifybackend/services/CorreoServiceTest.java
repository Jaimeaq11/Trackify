package com.jaime.trackifybackend.services;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

/** Envío de correos: por la API de Brevo si hay clave (Render bloquea el SMTP), si no por Gmail SMTP. */
class CorreoServiceTest {

    private static final String REMITENTE = "remitente@gmail.com";
    private static final String DESTINO = "piloto@test.com";

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer brevo = MockRestServiceServer.bindTo(builder).build();

    @Test
    void conClaveDeBrevoEnviaPorSuApiYNoPorSmtp() {
        brevo.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("api-key", "clave-brevo"))
                .andExpect(jsonPath("$.sender.email").value(REMITENTE))
                .andExpect(jsonPath("$.sender.name").value("Trackify"))
                .andExpect(jsonPath("$.to[0].email").value(DESTINO))
                .andExpect(jsonPath("$.subject").value("Confirma tu correo de Trackify"))
                .andExpect(jsonPath("$.htmlContent").exists())
                .andRespond(withStatus(HttpStatus.CREATED));

        new CorreoService(mailSender, REMITENTE, "clave-brevo", builder)
                .enviarVerificacion(DESTINO, "Piloto", "http://localhost:8080/verificar?token=abc");

        brevo.verify();
        verify(mailSender, never()).send(any(MimeMessage.class));
    }

    @Test
    void siBrevoFallaNoRompeElRegistro() {
        brevo.expect(requestTo("https://api.brevo.com/v3/smtp/email")).andRespond(withServerError());

        // No debe lanzar excepción: solo se registra el error
        new CorreoService(mailSender, REMITENTE, "clave-brevo", builder)
                .enviarRecuperacion(DESTINO, "Piloto", "http://localhost:8080/restablecer?token=abc");

        brevo.verify();
    }

    @Test
    void sinClaveDeBrevoSigueUsandoSmtp() {
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((Session) null));

        new CorreoService(mailSender, REMITENTE, "", builder)
                .enviarVerificacion(DESTINO, "Piloto", "http://localhost:8080/verificar?token=abc");

        verify(mailSender).send(any(MimeMessage.class));
    }
}

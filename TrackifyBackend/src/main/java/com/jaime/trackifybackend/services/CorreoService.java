package com.jaime.trackifybackend.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import java.util.List;
import java.util.Map;

/**
 * Envía los correos de la app: verificar el correo al registrarse, recuperar la contraseña y avisar de denuncias.
 * - Con BREVO_API_KEY: por la API HTTP de Brevo (Render gratis bloquea los puertos SMTP).
 * - Sin ella: por Gmail SMTP (sirve en local).
 * Si no hay remitente configurado (en local o en los tests), no envía nada y deja el enlace
 * en el log para poder probar igualmente.
 */
@Service
public class CorreoService {

    private static final Logger log = LoggerFactory.getLogger(CorreoService.class);

    private static final String URL_BREVO = "https://api.brevo.com/v3/smtp/email";

    private final JavaMailSender mailSender;
    private final String remitente;
    private final String claveBrevo;
    private final RestClient brevo;

    @Autowired
    public CorreoService(JavaMailSender mailSender,
                         @Value("${spring.mail.username:}") String remitente,
                         @Value("${app.brevo.api-key:}") String claveBrevo) {
        this(mailSender, remitente, claveBrevo, RestClient.builder());
    }

    /** Para los tests: permite simular la API de Brevo. */
    CorreoService(JavaMailSender mailSender, String remitente, String claveBrevo, RestClient.Builder builder) {
        this.mailSender = mailSender;
        this.remitente = remitente;
        this.claveBrevo = claveBrevo == null ? "" : claveBrevo.trim();
        this.brevo = builder.build();
    }

    @Async
    public void enviarRecuperacion(String para, String nombre, String enlace) {
        String saludo = (nombre == null || nombre.isBlank()) ? "Hola" : "Hola, " + nombre;
        String html = """
                <div style="font-family:Arial,sans-serif;max-width:480px;margin:auto;color:#0f172a">
                  <h2 style="color:#0284c7">Trackify</h2>
                  <p>%s:</p>
                  <p>Alguien (seguramente tú) ha pedido cambiar la contraseña de tu cuenta de Trackify.</p>
                  <p style="text-align:center;margin:28px 0">
                    <a href="%s" style="background:#38bdf8;color:#062638;padding:12px 22px;border-radius:10px;
                       text-decoration:none;font-weight:bold">Elegir nueva contraseña</a>
                  </p>
                  <p style="font-size:13px;color:#64748b">El enlace caduca en 30 minutos y solo sirve una vez.
                  Si no lo has pedido tú, ignora este correo: tu contraseña no cambia.</p>
                </div>
                """.formatted(saludo, enlace);

        enviar(para, "Cambia tu contraseña de Trackify", html, "recuperación", enlace);
    }

    @Async
    public void enviarVerificacion(String para, String nombre, String enlace) {
        String saludo = (nombre == null || nombre.isBlank()) ? "Hola" : "Hola, " + nombre;
        String html = """
                <div style="font-family:Arial,sans-serif;max-width:480px;margin:auto;color:#0f172a">
                  <h2 style="color:#0284c7">Trackify</h2>
                  <p>%s:</p>
                  <p>Gracias por registrarte en Trackify. Confirma que este correo es tuyo para activar la cuenta.</p>
                  <p style="text-align:center;margin:28px 0">
                    <a href="%s" style="background:#38bdf8;color:#062638;padding:12px 22px;border-radius:10px;
                       text-decoration:none;font-weight:bold">Verificar mi cuenta</a>
                  </p>
                  <p style="font-size:13px;color:#64748b">El enlace caduca en 24 horas y solo sirve una vez.
                  Si no te has registrado tú, ignora este correo: la cuenta no se activará.</p>
                </div>
                """.formatted(saludo, enlace);
        enviar(para, "Confirma tu correo de Trackify", html, "verificación", enlace);
    }

    /** Para los administradores. No dice a quién ni quién: eso se ve en el panel. */
    @Async
    public void enviarDenuncia(String para, String motivo, String enlace) {
        String html = """
                <div style="font-family:Arial,sans-serif;max-width:480px;margin:auto;color:#0f172a">
                  <h2 style="color:#0284c7">Trackify</h2>
                  <p>Hay una denuncia nueva en la comunidad.</p>
                  <p>Motivo: <strong>%s</strong></p>
                  <p style="text-align:center;margin:28px 0">
                    <a href="%s" style="background:#38bdf8;color:#062638;padding:12px 22px;border-radius:10px;
                       text-decoration:none;font-weight:bold">Ver denuncias</a>
                  </p>
                </div>
                """.formatted(motivo, enlace);
        enviar(para, "Denuncia nueva en Trackify", html, "denuncia", enlace);
    }

    /** Si no hay correo configurado, deja el enlace en el log; si falla el envío, solo lo registra. */
    private void enviar(String para, String asunto, String html, String tipo, String enlace) {
        if (remitente.isBlank()) {
            log.warn("Correo sin configurar (MAIL_USERNAME). Enlace de {} para {}: {}", tipo, para, enlace);
            return;
        }
        if (!claveBrevo.isBlank()) {
            enviarPorBrevo(para, asunto, html, tipo);
            return;
        }
        try {
            MimeMessage mensaje = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mensaje, "UTF-8");
            helper.setFrom(remitente, "Trackify");
            helper.setTo(para);
            helper.setSubject(asunto);
            helper.setText(html, true);
            mailSender.send(mensaje);
        } catch (MessagingException | MailException | java.io.UnsupportedEncodingException e) {
            log.error("No se pudo enviar el correo de {} a {}: {}", tipo, para, e.getMessage());
        }
    }

    /** API transaccional de Brevo: va por HTTPS (puerto 443), que Render no bloquea. */
    private void enviarPorBrevo(String para, String asunto, String html, String tipo) {
        Map<String, Object> cuerpo = Map.of(
                "sender", Map.of("name", "Trackify", "email", remitente),
                "to", List.of(Map.of("email", para)),
                "subject", asunto,
                "htmlContent", html);
        try {
            brevo.post()
                    .uri(URL_BREVO)
                    .header("api-key", claveBrevo)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(cuerpo)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            log.error("No se pudo enviar el correo de {} a {} por Brevo: {}", tipo, para, e.getMessage());
        }
    }
}

package com.jaime.trackifybackend.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

/**
 * Envía los correos de la app: verificar el correo al registrarse y recuperar la contraseña.
 * Si no hay credenciales de correo configuradas (en local o en los tests),
 * no envía nada y deja el enlace en el log para poder probar igualmente.
 */
@Service
public class CorreoService {

    private static final Logger log = LoggerFactory.getLogger(CorreoService.class);

    private final JavaMailSender mailSender;
    private final String remitente;

    public CorreoService(JavaMailSender mailSender, @Value("${spring.mail.username:}") String remitente) {
        this.mailSender = mailSender;
        this.remitente = remitente;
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

    /** Si no hay correo configurado, deja el enlace en el log; si falla el envío, solo lo registra. */
    private void enviar(String para, String asunto, String html, String tipo, String enlace) {
        if (remitente.isBlank()) {
            log.warn("Correo sin configurar (MAIL_USERNAME). Enlace de {} para {}: {}", tipo, para, enlace);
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
}

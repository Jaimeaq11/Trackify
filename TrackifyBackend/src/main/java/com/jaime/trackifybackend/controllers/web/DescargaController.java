package com.jaime.trackifybackend.controllers.web;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.time.Duration;
import java.util.Map;

/**
 * Descarga de la app Android: /descargar lleva a la última APK publicada (GitHub Releases)
 * y /descargar/qr.svg es el QR de esa misma dirección, para escanearlo desde el móvil.
 * También las páginas de privacidad y normas, con el correo de contacto.
 */
@Controller
public class DescargaController {

    private final String apkUrl;
    private final String urlPublica;
    private final String contacto;

    public DescargaController(@Value("${app.apk-url}") String apkUrl, @Value("${app.url-publica}") String urlPublica,
                              @Value("${app.contacto:}") String contacto) {
        this.apkUrl = apkUrl;
        this.contacto = contacto;
        this.urlPublica = urlPublica.endsWith("/") ? urlPublica.substring(0, urlPublica.length() - 1) : urlPublica;
    }

    @GetMapping("/descargar")
    public String descargar() {
        return "redirect:" + apkUrl;
    }

    @GetMapping(value = "/descargar/qr.svg", produces = "image/svg+xml")
    public ResponseEntity<String> qr() throws WriterException {
        BitMatrix matriz = new QRCodeWriter().encode(urlPublica + "/descargar", BarcodeFormat.QR_CODE, 0, 0,
                Map.of(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M, EncodeHintType.MARGIN, 2));
        int n = matriz.getWidth();
        StringBuilder svg = new StringBuilder()
                .append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ").append(n).append(' ').append(n)
                .append("\" shape-rendering=\"crispEdges\"><rect width=\"100%\" height=\"100%\" fill=\"#fff\"/><path fill=\"#070B14\" d=\"");
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (matriz.get(x, y)) svg.append('M').append(x).append(' ').append(y).append("h1v1h-1z");
            }
        }
        svg.append("\"/></svg>");
        return ResponseEntity.ok()
                .contentType(MediaType.valueOf("image/svg+xml"))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(1)))
                .body(svg.toString());
    }

    @GetMapping("/privacidad")
    public String privacidad(Model model) {
        model.addAttribute("contacto", contacto.isBlank() ? null : contacto);
        return "privacidad";
    }

    /** Si cambian de verdad, subir MiembroService.VERSION_NORMAS para que se vuelvan a aceptar. */
    @GetMapping("/normas")
    public String normas(Model model) {
        model.addAttribute("contacto", contacto.isBlank() ? null : contacto);
        return "normas";
    }
}

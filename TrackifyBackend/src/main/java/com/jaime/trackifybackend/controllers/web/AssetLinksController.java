package com.jaime.trackifybackend.controllers.web;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Android App Links: Android descarga este archivo al instalar la app para comprobar que la web
 * y la app son del mismo dueño. Si la huella de la firma de la APK está aquí, los enlaces
 * https://.../verificar del correo se abren directamente en la app en vez de en el navegador.
 * Las huellas (SHA-256 del certificado con el que se firma la APK) no son secretas.
 */
@RestController
public class AssetLinksController {

    private final String paquete;
    private final List<String> huellas;

    public AssetLinksController(@Value("${app.android.paquete}") String paquete,
                                @Value("${app.android.huellas}") String huellas) {
        this.paquete = paquete;
        this.huellas = Arrays.stream(huellas.split(","))
                .map(String::trim)
                .filter(h -> !h.isEmpty())
                .toList();
    }

    @GetMapping(value = "/.well-known/assetlinks.json", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<Map<String, Object>>> assetLinks() {
        return ResponseEntity.ok(List.of(Map.of(
                "relation", List.of("delegate_permission/common.handle_all_urls"),
                "target", Map.of(
                        "namespace", "android_app",
                        "package_name", paquete,
                        "sha256_cert_fingerprints", huellas))));
    }
}

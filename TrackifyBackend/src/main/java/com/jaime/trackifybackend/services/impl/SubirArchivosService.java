package com.jaime.trackifybackend.services.impl;

import com.jaime.trackifybackend.services.ISubirArchivosService;
import com.jaime.trackifybackend.services.LimpiaFotos;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;

/**
 * Guarda las fotos en Supabase Storage (bucket público "fotos"), así no se pierden
 * cuando Render reinicia o redespliega el servidor (su disco es efímero).
 * Sus enlaces son públicos, así que ninguna se guarda sin pasar antes por {@link LimpiaFotos}.
 * El nombre del archivo lo genera el servidor, nunca se usa el que manda el cliente.
 */
@Service
public class SubirArchivosService implements ISubirArchivosService {

    private final String supabaseUrl;
    private final String clave;
    private final String bucket;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(20)).build();

    public SubirArchivosService(@Value("${supabase.url}") String supabaseUrl,
                                @Value("${supabase.key}") String clave,
                                @Value("${supabase.bucket:fotos}") String bucket) {
        this.supabaseUrl = supabaseUrl.endsWith("/") ? supabaseUrl.substring(0, supabaseUrl.length() - 1) : supabaseUrl;
        this.clave = clave;
        this.bucket = bucket;
    }

    @Override
    public String subir(MultipartFile file, String carpeta) throws IOException {
        return subir(file.getBytes(), String.valueOf(file.getContentType()), carpeta);
    }

    @Override
    public String subir(byte[] datos, String tipo, String carpeta) throws IOException {
        String extension = switch (tipo) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
        String ruta = carpeta + "/" + UUID.randomUUID() + extension;

        HttpRequest peticion = HttpRequest.newBuilder(URI.create(supabaseUrl + "/storage/v1/object/" + bucket + "/" + ruta))
                .timeout(Duration.ofSeconds(60))
                .header("Authorization", "Bearer " + clave)
                .header("apikey", clave)
                .header("Content-Type", tipo.startsWith("image/") ? tipo : "image/jpeg")
                .header("Cache-Control", "max-age=31536000")
                .POST(HttpRequest.BodyPublishers.ofByteArray(LimpiaFotos.limpiar(datos)))
                .build();
        try {
            HttpResponse<String> respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofString());
            if (respuesta.statusCode() >= 300) {
                throw new IOException("Supabase Storage respondió " + respuesta.statusCode() + ": " + respuesta.body());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Subida interrumpida", e);
        }
        return prefijoPublico() + ruta;
    }

    @Override
    public byte[] descargar(String url) throws IOException {
        if (!esNuestra(url) || url.contains("..")) throw new IOException("No es una foto nuestra");
        HttpRequest peticion = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).GET().build();
        try {
            HttpResponse<byte[]> respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofByteArray());
            if (respuesta.statusCode() >= 300) throw new IOException("Supabase Storage respondió " + respuesta.statusCode());
            return respuesta.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Descarga interrumpida", e);
        }
    }

    @Override
    public boolean borrar(String url) {
        if (!esNuestra(url)) return false;
        String ruta = url.substring(prefijoPublico().length());
        if (ruta.contains("..")) return false;
        HttpRequest peticion = HttpRequest.newBuilder(URI.create(supabaseUrl + "/storage/v1/object/" + bucket + "/" + ruta))
                .timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + clave)
                .header("apikey", clave)
                .DELETE()
                .build();
        try {
            return http.send(peticion, HttpResponse.BodyHandlers.discarding()).statusCode() < 300;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    @Override
    public boolean esNuestra(String url) {
        return url != null && url.startsWith(prefijoPublico());
    }

    String prefijoPublico() {
        return supabaseUrl + "/storage/v1/object/public/" + bucket + "/";
    }
}

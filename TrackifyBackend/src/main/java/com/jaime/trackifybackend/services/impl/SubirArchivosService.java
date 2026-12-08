package com.jaime.trackifybackend.services.impl;

import com.jaime.trackifybackend.services.ISubirArchivosService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * Guarda las fotos de perfil en la carpeta local "uploads" (se sirven en /imagenes/perfiles/...).
 * El nombre del archivo lo genera el servidor, nunca se usa el que manda el navegador.
 */
@Service
public class SubirArchivosService implements ISubirArchivosService {

    private static final Path CARPETA = Paths.get("uploads");

    @Override
    public String copiar(MultipartFile file) throws IOException {
        String extension = switch (String.valueOf(file.getContentType())) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
        String nombre = UUID.randomUUID() + extension;

        Files.createDirectories(CARPETA);
        try (InputStream entrada = file.getInputStream()) {
            Files.copy(entrada, CARPETA.resolve(nombre), StandardCopyOption.REPLACE_EXISTING);
        }
        return nombre;
    }

    @Override
    public boolean borrar(String filename) {
        if (filename == null || filename.isBlank()) return false;
        try {
            Path archivo = CARPETA.resolve(filename).normalize();
            // Evita borrar nada fuera de la carpeta de subidas
            if (!archivo.startsWith(CARPETA)) return false;
            return Files.deleteIfExists(archivo);
        } catch (IOException e) {
            return false;
        }
    }
}

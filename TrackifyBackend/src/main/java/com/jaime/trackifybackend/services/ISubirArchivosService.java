package com.jaime.trackifybackend.services;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/** Almacén de fotos (perfil, motos y rutas). Al subirlas se les quita la ubicación y lo demás que apunta el móvil dentro. */
public interface ISubirArchivosService {

    /** Sube la imagen dentro de la carpeta indicada (ej. "perfiles") y devuelve su URL pública. */
    String subir(MultipartFile file, String carpeta) throws IOException;

    /** Igual, con la imagen ya en memoria y su tipo (ej. "image/jpeg"). */
    String subir(byte[] datos, String tipo, String carpeta) throws IOException;

    /** Descarga una foto nuestra a partir de su URL pública. */
    byte[] descargar(String url) throws IOException;

    /** Borra una foto a partir de su URL pública. Si no es nuestra (ej. foto de Google), no hace nada. */
    boolean borrar(String url);

    long MAX_BYTES = 5L * 1024 * 1024;

    /** Comprueba que el archivo sea una imagen válida. Devuelve el mensaje de error o null si está bien. */
    static String errorImagen(MultipartFile foto) {
        if (foto == null || foto.isEmpty()) return "No se ha recibido ninguna foto";
        String tipo = foto.getContentType();
        if (tipo == null || !(tipo.equals("image/jpeg") || tipo.equals("image/png") || tipo.equals("image/webp"))) {
            return "La foto tiene que ser JPG, PNG o WEBP";
        }
        if (foto.getSize() > MAX_BYTES) return "La foto no puede pesar más de 5 MB";
        return null;
    }

    /** true si la URL apunta a una foto de nuestro almacén. */
    boolean esNuestra(String url);

    /** La foto de quien entra con Google: la única de fuera que se admite. */
    static boolean esDeGoogle(String url) {
        try {
            java.net.URI uri = java.net.URI.create(url);
            return "https".equals(uri.getScheme()) && uri.getHost() != null && uri.getHost().endsWith(".googleusercontent.com");
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}

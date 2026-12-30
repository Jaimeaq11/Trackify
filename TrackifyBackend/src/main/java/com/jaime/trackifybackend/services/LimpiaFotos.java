package com.jaime.trackifybackend.services;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Quita de una foto los datos que el móvil apunta dentro (dónde se hizo, cuándo, con qué) antes de guardarla.
 * Trabaja con los bytes, sin descomprimir la imagen: no pierde calidad ni gasta memoria.
 * Se conserva solo lo que hace falta para verla bien, no se busca lo malo: así tampoco pasa un dato que no conozcamos.
 */
public final class LimpiaFotos {

    /** Bloques optativos de PNG que cambian cómo se ve (color, transparencia, animación); los obligatorios empiezan en mayúscula. */
    private static final Set<String> PNG_VISIBLES = Set.of("tRNS", "gAMA", "cHRM", "sRGB", "iCCP", "cICP", "sBIT", "bKGD", "pHYs",
            "acTL", "fcTL", "fdAT");
    private static final Set<String> WEBP_VISIBLES = Set.of("VP8X", "ICCP", "ANIM", "ANMF", "ALPH", "VP8 ", "VP8L");

    /** Marcas de la cabecera VP8X que dicen si hay EXIF y XMP. */
    private static final int WEBP_EXIF = 0x08, WEBP_XMP = 0x04;

    private LimpiaFotos() {
    }

    public static byte[] limpiar(byte[] foto) {
        try {
            if (empiezaPor(foto, 0, "\u00FF\u00D8\u00FF")) return jpg(foto);
            if (empiezaPor(foto, 0, "\u0089PNG\r\n\u001A\n")) return png(foto);
            if (empiezaPor(foto, 0, "RIFF") && empiezaPor(foto, 8, "WEBP")) return webp(foto);
        } catch (IndexOutOfBoundsException e) {
            // Está cortada o estropeada
        }
        throw ilegible();
    }

    /** El tipo de una foto ya limpia. */
    public static String tipo(byte[] limpia) {
        return switch (limpia[0] & 0xFF) {
            case 0xFF -> "image/jpeg";
            case 0x89 -> "image/png";
            default -> "image/webp";
        };
    }

    private static ErrorUsuario ilegible() {
        return ErrorUsuario.datos("No se ha podido leer la foto");
    }

    // ---------- JPG ----------

    private static byte[] jpg(byte[] foto) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream(foto.length);
        salida.write(foto, 0, 2);
        int giro = Miniatura.orientacion(foto);
        if (giro > 1 && giro <= 8) {
            byte[] exif = exifConGiro(giro);
            escribir(salida, "\u00FF\u00E1\0" + (char) (exif.length + 8) + "Exif\0\0");
            salida.writeBytes(exif);
        }

        boolean hayImagen = false;
        int i = 2;
        while (true) {
            if (octeto(foto, i) != 0xFF) throw ilegible();
            int marca = octeto(foto, i + 1);
            if (marca == 0xFF) { // relleno entre bloques
                i++;
                continue;
            }
            if (marca == 0xD9) {
                // Lo que venga detrás es otra foto (HDR, retrato), con sus propios datos: no se copia
                if (!hayImagen) throw ilegible();
                salida.write(foto, i, 2);
                return salida.toByteArray();
            }
            int fin = i + 2 + (octeto(foto, i + 2) << 8 | octeto(foto, i + 3));
            if (fin > foto.length) throw ilegible();
            if (marca == 0xDA) { // empieza la imagen: sigue hasta la próxima marca de verdad
                hayImagen = true;
                while (!(octeto(foto, fin) == 0xFF && esMarca(octeto(foto, fin + 1)))) fin++;
            }
            if (seConserva(foto, i, marca)) salida.write(foto, i, fin - i);
            i = fin;
        }
    }

    /** Dentro de la imagen, FF 00 es un dato, y de FF D0 a FF D7 son marcas de sincronía. */
    private static boolean esMarca(int octeto) {
        return octeto != 0x00 && octeto != 0xFF && !(octeto >= 0xD0 && octeto <= 0xD7);
    }

    private static boolean seConserva(byte[] foto, int i, int marca) {
        if (marca == 0xE0) return empiezaPor(foto, i + 4, "JFIF\0");
        if (marca == 0xE2) return empiezaPor(foto, i + 4, "ICC_PROFILE\0");
        if (marca == 0xEE) return empiezaPor(foto, i + 4, "Adobe"); // dice cómo están guardados los colores
        boolean datosAparte = marca >= 0xE1 && marca <= 0xEF;
        boolean comentario = marca == 0xFE;
        return !datosAparte && !comentario;
    }

    // ---------- PNG ----------

    private static byte[] png(byte[] foto) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream(foto.length);
        salida.write(foto, 0, 8);
        ByteBuffer b = ByteBuffer.wrap(foto);
        int i = 8;
        while (true) {
            int largo = b.getInt(i);
            if (largo < 0 || largo > foto.length - i - 12) throw ilegible();
            String tipo = tipo(foto, i + 4);
            if (Character.isUpperCase(tipo.charAt(0)) || PNG_VISIBLES.contains(tipo)) salida.write(foto, i, largo + 12);
            if (tipo.equals("IEND")) return salida.toByteArray();
            i += largo + 12;
        }
    }

    // ---------- WEBP ----------

    private static byte[] webp(byte[] foto) {
        ByteBuffer b = ByteBuffer.wrap(foto).order(ByteOrder.LITTLE_ENDIAN);
        int declarado = b.getInt(4);
        if (declarado < 4 || declarado > foto.length - 8) throw ilegible();
        int total = declarado + 8;

        ByteArrayOutputStream dentro = new ByteArrayOutputStream(total);
        escribir(dentro, "WEBP");
        int marcas = -1; // dónde quedan en la salida
        int giro = 1;
        boolean hayImagen = false;
        for (int i = 12; i + 8 <= total; ) {
            String tipo = tipo(foto, i);
            int largo = b.getInt(i + 4);
            if (largo < 0 || largo > total - i - 8) throw ilegible();
            int fin = Math.min(total, i + 8 + largo + largo % 2);
            if (tipo.equals("EXIF")) {
                int tiff = empiezaPor(foto, i + 8, "Exif\0\0") ? i + 14 : i + 8;
                giro = Miniatura.orientacionTiff(foto, tiff);
            } else if (WEBP_VISIBLES.contains(tipo)) {
                if (tipo.equals("VP8X")) marcas = dentro.size() + 8 + 8; // RIFF y tamaño; tipo y largo
                else if (tipo.equals("VP8 ") || tipo.equals("VP8L") || tipo.equals("ANMF")) hayImagen = true;
                dentro.write(foto, i, fin - i);
            }
            i = fin;
        }
        if (!hayImagen) throw ilegible();

        // El EXIF solo puede ir si hay cabecera VP8X que lo anuncie
        boolean conGiro = marcas >= 0 && giro > 1 && giro <= 8;
        if (conGiro) {
            byte[] exif = exifConGiro(giro);
            escribir(dentro, "EXIF");
            dentro.writeBytes(entero(exif.length));
            dentro.writeBytes(exif);
        }

        ByteArrayOutputStream salida = new ByteArrayOutputStream(dentro.size() + 8);
        escribir(salida, "RIFF");
        salida.writeBytes(entero(dentro.size()));
        salida.writeBytes(dentro.toByteArray());
        byte[] limpia = salida.toByteArray();
        if (marcas >= 0) limpia[marcas] = (byte) (limpia[marcas] & ~(WEBP_EXIF | WEBP_XMP) | (conGiro ? WEBP_EXIF : 0));
        return limpia;
    }

    // ---------- Comunes ----------

    /** Un EXIF con un único dato: cómo está girada la foto. */
    private static byte[] exifConGiro(int giro) {
        return new byte[]{'M', 'M', 0, 42, 0, 0, 0, 8, 0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, (byte) giro, 0, 0, 0, 0, 0, 0};
    }

    private static byte[] entero(int n) {
        return ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(n).array();
    }

    private static int octeto(byte[] b, int i) {
        return b[i] & 0xFF;
    }

    private static String tipo(byte[] b, int i) {
        return new String(b, i, 4, StandardCharsets.ISO_8859_1);
    }

    private static void escribir(ByteArrayOutputStream salida, String texto) {
        salida.writeBytes(texto.getBytes(StandardCharsets.ISO_8859_1));
    }

    private static boolean empiezaPor(byte[] b, int desde, String texto) {
        if (b.length < desde + texto.length()) return false;
        return new String(b, desde, texto.length(), StandardCharsets.ISO_8859_1).equals(texto);
    }
}

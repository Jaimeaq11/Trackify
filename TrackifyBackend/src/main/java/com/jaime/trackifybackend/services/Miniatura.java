package com.jaime.trackifybackend.services;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

/** Copia pequeña de una foto para los listados, en JPEG. */
public final class Miniatura {

    /** El lado corto, porque en el listado se ven recortadas en cuadrado. */
    static final int LADO_PX = 300;

    private Miniatura() {
    }

    /** Devuelve la copia pequeña, o null si Java no sabe leer la imagen (p. ej. WEBP). */
    public static byte[] crear(byte[] foto) {
        try (ImageInputStream entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(foto))) {
            Iterator<ImageReader> lectores = ImageIO.getImageReaders(entrada);
            if (!lectores.hasNext()) return null;
            ImageReader lector = lectores.next();
            try {
                lector.setInput(entrada, true, true);
                // Se lee ya reducida (un píxel de cada N): una foto enorme entera no cabría en memoria
                int salto = Math.max(1, Math.min(lector.getWidth(0), lector.getHeight(0)) / (LADO_PX * 2));
                ImageReadParam param = lector.getDefaultReadParam();
                param.setSourceSubsampling(salto, salto, 0, 0);
                return aJpeg(reducir(lector.read(0, param), orientacion(foto)));
            } finally {
                lector.dispose();
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static BufferedImage reducir(BufferedImage original, int orientacion) {
        double escala = Math.min(1, (double) LADO_PX / Math.min(original.getWidth(), original.getHeight()));
        int ancho = Math.max(1, (int) Math.round(original.getWidth() * escala));
        int alto = Math.max(1, (int) Math.round(original.getHeight() * escala));
        boolean deLado = orientacion == 6 || orientacion == 8;

        BufferedImage mini = new BufferedImage(deLado ? alto : ancho, deLado ? ancho : alto, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = mini.createGraphics();
        g.setColor(Color.WHITE); // fondo de las PNG transparentes
        g.fillRect(0, 0, mini.getWidth(), mini.getHeight());
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        switch (orientacion) {
            case 3 -> { g.translate(ancho, alto); g.rotate(Math.PI); }
            case 6 -> { g.translate(alto, 0); g.rotate(Math.PI / 2); }
            case 8 -> { g.translate(0, ancho); g.rotate(-Math.PI / 2); }
            default -> { }
        }
        g.drawImage(original, 0, 0, ancho, alto, null);
        g.dispose();
        return mini;
    }

    private static byte[] aJpeg(BufferedImage imagen) throws IOException {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        ImageIO.write(imagen, "jpg", salida);
        return salida.toByteArray();
    }

    /**
     * Giro que apunta el móvil en los datos EXIF del JPEG (3 = 180°, 6 = 90°, 8 = 270°; 1 = derecha).
     * El navegador lo aplica solo, pero ImageIO no, y la miniatura saldría tumbada.
     */
    static int orientacion(byte[] foto) {
        try {
            ByteBuffer b = ByteBuffer.wrap(foto);
            if (b.getShort(0) != (short) 0xFFD8) return 1;
            int i = 2;
            while ((b.get(i) & 0xFF) == 0xFF && (b.get(i + 1) & 0xFF) != 0xDA) {
                boolean exif = (b.get(i + 1) & 0xFF) == 0xE1
                        && new String(foto, i + 4, 4, StandardCharsets.US_ASCII).equals("Exif");
                if (exif) return orientacionTiff(foto, i + 10);
                i += 2 + (b.getShort(i + 2) & 0xFFFF);
            }
            return 1;
        } catch (IndexOutOfBoundsException e) {
            return 1;
        }
    }

    /** Lo mismo, si ya se sabe dónde empiezan los datos EXIF (en WEBP van en otro sitio). */
    static int orientacionTiff(byte[] foto, int tiff) {
        try {
            ByteBuffer b = ByteBuffer.wrap(foto);
            b.order(b.get(tiff) == 'I' ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
            int tabla = tiff + b.getInt(tiff + 4);
            int entradas = b.getShort(tabla) & 0xFFFF;
            for (int n = 0; n < entradas; n++) {
                int entrada = tabla + 2 + n * 12;
                if (b.getShort(entrada) == 0x0112) return b.getShort(entrada + 8);
            }
            return 1;
        } catch (IndexOutOfBoundsException e) {
            return 1;
        }
    }
}

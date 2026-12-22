package com.jaime.trackifybackend.services;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/** Copia pequeña de las fotos de ruta: tamaño, giro del móvil e imágenes que no se pueden leer. */
class MiniaturaTest {

    @Test
    void elLadoCortoQuedaEn300() throws IOException {
        BufferedImage mini = leer(Miniatura.crear(imagen(1600, 1200, "jpg")));

        assertThat(mini.getHeight()).isEqualTo(300);
        assertThat(mini.getWidth()).isEqualTo(400);
    }

    @Test
    void unaFotoPequenaNoSeAgranda() throws IOException {
        BufferedImage mini = leer(Miniatura.crear(imagen(120, 90, "png")));

        assertThat(mini.getWidth()).isEqualTo(120);
        assertThat(mini.getHeight()).isEqualTo(90);
    }

    @Test
    void respetaElGiroQueApuntaElMovil() throws IOException {
        // La mitad izquierda es roja: girada 90° a la derecha, el rojo queda arriba; a la izquierda, abajo
        BufferedImage derecha = leer(Miniatura.crear(conExif(imagen(800, 600, "jpg"), 6)));
        BufferedImage izquierda = leer(Miniatura.crear(conExif(imagen(800, 600, "jpg"), 8)));
        BufferedImage alReves = leer(Miniatura.crear(conExif(imagen(800, 600, "jpg"), 3)));

        assertThat(derecha.getWidth()).isEqualTo(300);
        assertThat(derecha.getHeight()).isEqualTo(400);
        assertThat(esRojo(derecha, 150, 50)).isTrue();
        assertThat(esRojo(derecha, 150, 350)).isFalse();
        assertThat(esRojo(izquierda, 150, 350)).isTrue();
        assertThat(esRojo(izquierda, 150, 50)).isFalse();
        assertThat(esRojo(alReves, 350, 150)).isTrue();
        assertThat(esRojo(alReves, 50, 150)).isFalse();
    }

    @Test
    void siNoSePuedeLeerDevuelveNull() {
        assertThat(Miniatura.crear("RIFF----WEBPVP8 ".getBytes())).isNull();
        assertThat(Miniatura.crear(new byte[0])).isNull();
        assertThat(Miniatura.crear(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE1})).isNull();
    }

    private static boolean esRojo(BufferedImage img, int x, int y) {
        Color c = new Color(img.getRGB(x, y));
        return c.getRed() > 200 && c.getBlue() < 60;
    }

    private static BufferedImage leer(byte[] datos) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(datos));
    }

    /** Mitad izquierda roja y derecha azul. */
    static byte[] imagen(int ancho, int alto, String formato) throws IOException {
        BufferedImage img = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, ancho / 2, alto);
        g.setColor(Color.BLUE);
        g.fillRect(ancho / 2, 0, ancho - ancho / 2, alto);
        g.dispose();
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        ImageIO.write(img, formato, salida);
        return salida.toByteArray();
    }

    /** Mete un bloque EXIF con solo la orientación, como el que escribe la cámara del móvil. */
    private static byte[] conExif(byte[] jpg, int orientacion) throws IOException {
        byte[] exif = {
                (byte) 0xFF, (byte) 0xE1, 0, 34, 'E', 'x', 'i', 'f', 0, 0,
                'M', 'M', 0, 42, 0, 0, 0, 8,
                0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, (byte) orientacion, 0, 0,
                0, 0, 0, 0
        };
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        salida.write(jpg, 0, 2);
        salida.write(exif);
        salida.write(jpg, 2, jpg.length - 2);
        return salida.toByteArray();
    }
}

package com.jaime.trackifybackend.services;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Ninguna foto conserva lo que el móvil apunta dentro (ubicación, modelo, fecha), pero sí su giro y su imagen. */
public class LimpiaFotosTest {

    /** Hace de coordenadas: si aparece en la foto limpia, se ha escapado. */
    public static final String SECRETO = "UBICACION-SECRETA";

    @Test
    void jpgPierdeLaUbicacionYConservaElGiro() throws IOException {
        byte[] limpia = LimpiaFotos.limpiar(jpgConUbicacion(6));

        assertThat(texto(limpia)).doesNotContain(SECRETO);
        assertThat(Miniatura.orientacion(limpia)).isEqualTo(6);
        mismaImagen(limpia, 80, 60);
    }

    @Test
    void jpgSinGiroSeQuedaSinExif() throws IOException {
        assertThat(texto(LimpiaFotos.limpiar(jpgConUbicacion(1)))).doesNotContain("Exif");
    }

    @Test
    void jpgConservaElColorYPierdeLosDemasBloques() throws IOException {
        byte[] jpg = MiniaturaTest.imagen(80, 60, "jpg");
        byte[] foto = unir(corta(jpg, 0, 2),
                bloqueJpg(0xE2, "ICC_PROFILE\0\1\1perfil-de-color"),
                bloqueJpg(0xE1, "http://ns.adobe.com/xap/1.0/\0" + SECRETO),
                bloqueJpg(0xED, SECRETO), bloqueJpg(0xE5, SECRETO), bloqueJpg(0xFE, SECRETO),
                corta(jpg, 2, jpg.length));

        String limpia = texto(LimpiaFotos.limpiar(foto));

        assertThat(limpia).doesNotContain(SECRETO).contains("perfil-de-color");
    }

    @Test
    void jpgPierdeLaSegundaFotoDeDentro() throws IOException {
        // Las fotos HDR y de retrato llevan otra foto detrás, con sus propios datos
        byte[] foto = unir(MiniaturaTest.imagen(80, 60, "jpg"), jpgConUbicacion(1));

        byte[] limpia = LimpiaFotos.limpiar(foto);

        assertThat(texto(limpia)).doesNotContain(SECRETO);
        assertThat(limpia).endsWith(0xFF, 0xD9);
        mismaImagen(limpia, 80, 60);
    }

    @Test
    void pngPierdeLosTextos() throws IOException {
        byte[] png = MiniaturaTest.imagen(80, 60, "png");
        int trasCabecera = 8 + 25; // firma + IHDR
        byte[] foto = unir(corta(png, 0, trasCabecera),
                bloquePng("tEXt", SECRETO), bloquePng("iTXt", SECRETO), bloquePng("eXIf", SECRETO), bloquePng("raRo", SECRETO),
                corta(png, trasCabecera, png.length), SECRETO.getBytes(StandardCharsets.ISO_8859_1));

        byte[] limpia = LimpiaFotos.limpiar(foto);

        assertThat(texto(limpia)).doesNotContain(SECRETO);
        mismaImagen(limpia, 80, 60);
    }

    @Test
    void webpPierdeExifYXmpYCuadraSuTamano() {
        byte[] foto = webp(6);

        byte[] limpia = LimpiaFotos.limpiar(foto);

        assertThat(texto(limpia)).doesNotContain(SECRETO).doesNotContain("XMP ").contains("ALPH").contains("imagen!");
        ByteBuffer b = ByteBuffer.wrap(limpia).order(ByteOrder.LITTLE_ENDIAN);
        assertThat(b.getInt(4)).isEqualTo(limpia.length - 8);
        assertThat(limpia[20]).as("marcas: transparencia y el EXIF con solo el giro").isEqualTo((byte) (0x10 | 0x08));
        assertThat(LimpiaFotos.limpiar(webp(1))[20]).as("sin giro no queda EXIF").isEqualTo((byte) 0x10);
    }

    @Test
    void limpiarDosVecesDaLoMismo() throws IOException {
        for (byte[] foto : new byte[][]{jpgConUbicacion(8), MiniaturaTest.imagen(80, 60, "png"), webp(6)}) {
            byte[] una = LimpiaFotos.limpiar(foto);
            assertThat(LimpiaFotos.limpiar(una)).isEqualTo(una);
        }
    }

    @Test
    void siNoEsUnaFotoLoDice() throws IOException {
        byte[] jpg = MiniaturaTest.imagen(80, 60, "jpg"), png = MiniaturaTest.imagen(80, 60, "png");
        for (byte[] mala : new byte[][]{{}, {1, 2, 3}, "RIFF----WEBPVP8 ".getBytes(), corta(jpg, 0, 40), corta(png, 0, 40), corta(webp(1), 0, 40)}) {
            assertThatThrownBy(() -> LimpiaFotos.limpiar(mala))
                    .isInstanceOf(ErrorUsuario.class).hasMessage("No se ha podido leer la foto");
        }
    }

    // ---------- Fotos de prueba ----------

    public static byte[] jpgConUbicacion(int orientacion) throws IOException {
        byte[] jpg = MiniaturaTest.imagen(80, 60, "jpg");
        return unir(corta(jpg, 0, 2), bloqueJpg(0xE1, "Exif\0\0" + tiff(orientacion)), corta(jpg, 2, jpg.length));
    }

    /** Datos EXIF con el giro y, detrás, lo que no debe salir. */
    private static String tiff(int orientacion) {
        byte[] t = {'M', 'M', 0, 42, 0, 0, 0, 8, 0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, (byte) orientacion, 0, 0, 0, 0, 0, 0};
        return texto(t) + SECRETO;
    }

    private static byte[] webp(int orientacion) {
        String vp8x = "\u001C\0\0\0" + "\u004F\0\0" + "\u003B\0\0"; // transparencia + EXIF + XMP, 80 x 60
        byte[] dentro = unir("WEBP".getBytes(), bloqueWebp("VP8X", vp8x), bloqueWebp("ALPH", "alfa"), bloqueWebp("VP8 ", "imagen!"),
                bloqueWebp("EXIF", tiff(orientacion)), bloqueWebp("XMP ", SECRETO));
        return unir("RIFF".getBytes(), entero(dentro.length, ByteOrder.LITTLE_ENDIAN), dentro);
    }

    private static byte[] bloqueJpg(int marca, String datos) {
        int largo = datos.length() + 2;
        return unir(new byte[]{(byte) 0xFF, (byte) marca, (byte) (largo >> 8), (byte) largo}, bytes(datos));
    }

    private static byte[] bloquePng(String tipo, String datos) {
        CRC32 crc = new CRC32();
        crc.update(bytes(tipo + datos));
        return unir(entero(datos.length(), ByteOrder.BIG_ENDIAN), bytes(tipo + datos), entero((int) crc.getValue(), ByteOrder.BIG_ENDIAN));
    }

    private static byte[] bloqueWebp(String tipo, String datos) {
        return unir(bytes(tipo), entero(datos.length(), ByteOrder.LITTLE_ENDIAN), bytes(datos), new byte[datos.length() % 2]);
    }

    private static byte[] entero(int n, ByteOrder orden) {
        return ByteBuffer.allocate(4).order(orden).putInt(n).array();
    }

    private static byte[] corta(byte[] b, int desde, int hasta) {
        return java.util.Arrays.copyOfRange(b, desde, hasta);
    }

    private static byte[] unir(byte[]... partes) {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        for (byte[] p : partes) salida.writeBytes(p);
        return salida.toByteArray();
    }

    private static byte[] bytes(String s) {
        return s.getBytes(StandardCharsets.ISO_8859_1);
    }

    public static String texto(byte[] b) {
        return new String(b, StandardCharsets.ISO_8859_1);
    }

    private static void mismaImagen(byte[] foto, int ancho, int alto) throws IOException {
        BufferedImage img = ImageIO.read(new ByteArrayInputStream(foto));
        assertThat(img.getWidth()).isEqualTo(ancho);
        assertThat(img.getHeight()).isEqualTo(alto);
    }
}

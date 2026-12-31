package com.jaime.trackifybackend.comunidad;

import com.jaime.trackifybackend.comunidad.RecorteRuta.Zona;
import com.jaime.trackifybackend.services.Trazada.Punto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

/**
 * El círculo que tapa la salida o la llegada. Con la puerta en el centro bastaría una ruta que salga por una calle y
 * vuelva por otra para calcularla con los dos cortes, así que se desplaza, como en los sitios ocultos. Aquí no hay
 * dónde guardar el desvío: sale de una clave del servidor, del dueño y de la zona. Al azar cada vez no valdría, porque
 * con muchas rutas se podría hacer la media.
 * Si cambia jwt.secret hay que recalcular todo lo publicado: si no, cada casa tendría dos centros y se acotaría más.
 */
@Component
class DesvioPuntas {

    static final double DESVIO_MINIMO_KM = 0.075, DESVIO_MAXIMO_KM = 0.13;

    /** 350 m: con el desvío y el margen máximos, todavía tapa los 200 m de alrededor. */
    static final double RADIO_KM = RecorteRuta.OCULTO_EN_LAS_PUNTAS_KM + DESVIO_MAXIMO_KM + RecorteRuta.MISMA_PUNTA_KM;

    private static final double KM_POR_GRADO = 111.195;
    /**
     * 500 m. Una casa junto a una línea puede salir con dos centros, y con casillas más grandes pasaría menos. Pero dos
     * sitios del mismo dueño compartirían desvío más a menudo: quien sepa la salida exacta de uno sacaría la del otro.
     */
    private static final double CUADRICULA_GRADOS = 0.5 / KM_POR_GRADO;

    private final SecretKeySpec clave;

    DesvioPuntas(@Value("${jwt.secret}") String secreto) {
        clave = clave(hmac(clave(secreto.getBytes(StandardCharsets.UTF_8)), "recorte-puntas"));
    }

    Zona circulo(Long duenioId, Punto punta) {
        long fila = (long) Math.floor(punta.latitud() / CUADRICULA_GRADOS);
        long columna = (long) Math.floor(punta.longitud() * coseno((fila + 0.5) * CUADRICULA_GRADOS) / CUADRICULA_GRADOS);
        ByteBuffer azar = ByteBuffer.wrap(hmac(clave, duenioId + ":" + fila + ":" + columna));

        double angulo = entreCeroYUno(azar.getLong()) * 2 * Math.PI;
        double minimo2 = DESVIO_MINIMO_KM * DESVIO_MINIMO_KM, maximo2 = DESVIO_MAXIMO_KM * DESVIO_MAXIMO_KM;
        double desvio = Math.sqrt(minimo2 + entreCeroYUno(azar.getLong()) * (maximo2 - minimo2)); // repartido por todo el anillo
        return new Zona(punta.latitud() + desvio * Math.cos(angulo) / KM_POR_GRADO,
                punta.longitud() + desvio * Math.sin(angulo) / (KM_POR_GRADO * coseno(punta.latitud())), RADIO_KM);
    }

    private static double coseno(double latitud) {
        return Math.max(0.01, Math.cos(Math.toRadians(latitud)));
    }

    private static double entreCeroYUno(long bits) {
        return (bits >>> 11) * 0x1.0p-53;
    }

    private static SecretKeySpec clave(byte[] bytes) {
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    private static byte[] hmac(SecretKeySpec clave, String texto) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(clave);
            return mac.doFinal(texto.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo calcular el desvío", e);
        }
    }
}

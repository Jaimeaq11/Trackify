package com.jaime.trackifybackend.services;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.function.BiPredicate;

/**
 * Versión reducida del recorrido de una ruta, para dibujarla en pequeño en el listado sin mandar
 * todos sus puntos: unos {@link #MAX_PUNTOS}, "latitud,longitud,inclinación" separados por ";".
 * Donde no hubo GPS, o hay un salto imposible, van dos seguidos (";;"): ahí no se dibuja línea.
 */
public final class Trazada {

    static final int MAX_PUNTOS = 60;

    /** Entre dos puntos seguidos no se avanza tanto: es un hueco o un salto del GPS (igual que en la app, Tramos.kt). */
    static final double SALTO_KM = 0.5;

    public record Punto(double latitud, double longitud, double inclinacion) {
    }

    private Trazada() {
    }

    /** El dispositivo manda 0,0 mientras no tiene señal GPS. */
    public static boolean conGps(double latitud, double longitud) {
        return Math.abs(latitud) > 0.0001 || Math.abs(longitud) > 0.0001;
    }

    public static boolean haySalto(double lat1, double lon1, double lat2, double lon2) {
        return distanciaKm(lat1, lon1, lat2, lon2) > SALTO_KM;
    }

    public static double distanciaKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(dLon / 2), 2);
        return 6371.0 * 2 * Math.asin(Math.sqrt(a));
    }

    /** Vacía si la ruta no tiene puntos con GPS. */
    static String de(List<Punto> puntos) {
        return de(puntos, MAX_PUNTOS);
    }

    public static String de(List<Punto> puntos, int maximo) {
        return de(puntos, maximo, (a, b) -> false);
    }

    /** @param noUnir pares de puntos, ya de los que se dibujan, entre los que tampoco puede haber línea */
    public static String de(List<Punto> puntos, int maximo, BiPredicate<Punto, Punto> noUnir) {
        List<Punto> validos = new ArrayList<>();
        BitSet cortes = new BitSet(); // puntos en los que la línea vuelve a empezar
        boolean hueco = false;
        for (Punto p : puntos) {
            if (!conGps(p.latitud(), p.longitud())) {
                hueco = true;
                continue;
            }
            if (!validos.isEmpty()) {
                Punto anterior = validos.get(validos.size() - 1);
                if (hueco || haySalto(anterior.latitud(), anterior.longitud(), p.latitud(), p.longitud())) {
                    cortes.set(validos.size());
                }
            }
            hueco = false;
            validos.add(p);
        }

        // Repartidos por igual, con la salida y la llegada siempre dentro, y los dos lados de cada corte
        int n = validos.size();
        int tramos = Math.min(n, maximo);
        TreeSet<Integer> elegidos = new TreeSet<>();
        for (int i = 0; i < tramos; i++) elegidos.add(tramos == 1 ? 0 : (int) Math.round(i * (n - 1.0) / (tramos - 1)));
        cortes.stream().forEach(c -> {
            elegidos.add(c - 1);
            elegidos.add(c);
        });

        StringBuilder texto = new StringBuilder();
        int anterior = -1;
        for (int indice : elegidos) {
            // La mayor inclinación desde el punto anterior: si no, se perderían las curvas de en medio
            double maxima = 0;
            for (int j = anterior + 1; j <= indice; j++) maxima = Math.max(maxima, validos.get(j).inclinacion());
            Punto p = validos.get(indice);
            if (anterior >= 0) texto.append(cortes.get(indice) || noUnir.test(validos.get(anterior), p) ? ";;" : ";");
            texto.append(String.format(Locale.US, "%.5f,%.5f,%.0f", p.latitud(), p.longitud(), maxima));
            anterior = indice;
        }
        return texto.toString();
    }
}

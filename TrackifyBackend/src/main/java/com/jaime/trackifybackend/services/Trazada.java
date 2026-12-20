package com.jaime.trackifybackend.services;

import java.util.List;
import java.util.Locale;

/**
 * Versión reducida del recorrido de una ruta, para dibujarla en pequeño en el listado sin mandar
 * todos sus puntos: como mucho {@link #MAX_PUNTOS}, "latitud,longitud,inclinación" separados por ";".
 */
final class Trazada {

    static final int MAX_PUNTOS = 60;

    record Punto(double latitud, double longitud, double inclinacion) {
        /** El dispositivo manda 0,0 mientras no tiene señal GPS. */
        boolean conGps() {
            return Math.abs(latitud) > 0.0001 || Math.abs(longitud) > 0.0001;
        }
    }

    private Trazada() {
    }

    /** Vacía si la ruta no tiene puntos con GPS. */
    static String de(List<Punto> puntos) {
        List<Punto> validos = puntos.stream().filter(Punto::conGps).toList();
        int n = validos.size();
        int tramos = Math.min(n, MAX_PUNTOS);
        StringBuilder texto = new StringBuilder();
        for (int i = 0; i < tramos; i++) {
            // Repartidos por igual, con la salida y la llegada siempre dentro
            int indice = tramos == 1 ? 0 : (int) Math.round(i * (n - 1.0) / (tramos - 1));
            int anterior = i == 0 ? -1 : (int) Math.round((i - 1) * (n - 1.0) / (tramos - 1));
            // La mayor inclinación desde el punto anterior: si no, se perderían las curvas de en medio
            double maxima = 0;
            for (int j = anterior + 1; j <= indice; j++) maxima = Math.max(maxima, validos.get(j).inclinacion());
            Punto p = validos.get(indice);
            if (i > 0) texto.append(';');
            texto.append(String.format(Locale.US, "%.5f,%.5f,%.0f", p.latitud(), p.longitud(), maxima));
        }
        return texto.toString();
    }
}

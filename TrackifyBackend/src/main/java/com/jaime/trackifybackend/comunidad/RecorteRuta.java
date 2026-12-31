package com.jaime.trackifybackend.comunidad;

import com.jaime.trackifybackend.services.Trazada;
import com.jaime.trackifybackend.services.Trazada.Punto;

import java.util.ArrayList;
import java.util.List;

/**
 * El recorrido de una ruta tal como lo ven los demás: sin lo que pasa cerca de los sitios ocultos de su dueño
 * y sin inclinación (con la curva y la inclinación se podría calcular la velocidad).
 */
public final class RecorteRuta {

    /** Más que en el listado: se ve en un mapa grande. */
    static final int MAX_PUNTOS = 300;

    /** Con menos que esto a la vista no se enseña mapa: quedaría un trozo alrededor de casa. */
    static final double MINIMO_VISIBLE_KM = 2;

    /** Un sitio oculto, con el centro ya desplazado (no es el punto real). */
    public record Zona(double latitud, double longitud, double distanciaKm) {
        boolean contiene(Punto p) {
            return Trazada.distanciaKm(latitud, longitud, p.latitud(), p.longitud()) <= distanciaKm;
        }
    }

    private RecorteRuta() {
    }

    /** Si algún tramo de la ruta cae cerca de un sitio oculto. */
    static boolean ocultaAlgo(List<Punto> puntos, List<Zona> zonas) {
        return puntos.stream().anyMatch(p -> Trazada.conGps(p.latitud(), p.longitud()) && zonas.stream().anyMatch(z -> z.contiene(p)));
    }

    /** Mismo formato que {@link Trazada}. Vacío si no hay nada que enseñar. */
    public static String de(List<Punto> puntos, List<Zona> zonas) {
        List<Punto> visibles = new ArrayList<>(puntos.size());
        double km = 0;
        Punto anterior = null;
        for (Punto p : puntos) {
            boolean seVe = Trazada.conGps(p.latitud(), p.longitud()) && zonas.stream().noneMatch(z -> z.contiene(p));
            // Lo oculto pasa a ser "sin GPS": la trazada ya corta la línea ahí
            visibles.add(seVe ? new Punto(p.latitud(), p.longitud(), 0) : new Punto(0, 0, 0));
            if (seVe && anterior != null
                    && !Trazada.haySalto(anterior.latitud(), anterior.longitud(), p.latitud(), p.longitud())) {
                km += Trazada.distanciaKm(anterior.latitud(), anterior.longitud(), p.latitud(), p.longitud());
            }
            anterior = seVe ? p : null;
        }
        return km < MINIMO_VISIBLE_KM ? "" : Trazada.de(visibles, MAX_PUNTOS);
    }
}

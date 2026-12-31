package com.jaime.trackifybackend.comunidad;

import com.jaime.trackifybackend.services.Trazada;
import com.jaime.trackifybackend.services.Trazada.Punto;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * El recorrido de una ruta tal como lo ven los demás: sin las puntas, sin lo que pasa cerca de los sitios ocultos
 * de su dueño y sin inclinación (con la curva y la inclinación se podría calcular la velocidad).
 */
public final class RecorteRuta {

    /** Más que en el listado: se ve en un mapa grande. */
    static final int MAX_PUNTOS = 300;

    /** Con menos que esto a la vista no se enseña mapa: quedaría un trozo alrededor de casa. */
    static final double MINIMO_VISIBLE_KM = 2;

    /** Lo que se quita siempre al salir y al llegar, para tapar la puerta de quien no ha marcado ningún sitio. */
    static final double OCULTO_EN_LAS_PUNTAS_KM = 0.2;

    /** Dos posibles puntas más cerca que esto llevan un solo círculo. */
    static final double MISMA_PUNTA_KM = 0.02;

    /** Con más posibles puntas que estas el GPS no dice nada fiable de dónde se sale: mejor sin mapa. */
    static final int MAX_PUNTAS = 50;

    /**
     * Hasta dónde se buscan saltos del GPS desde cada punta: 10 minutos o 3 km, lo que sea más. Se graba como mucho un
     * punto por segundo, así que 600 son 10 minutos o más. Más adentro serán túneles, no la puerta.
     */
    private static final int PUNTOS_CON_SALTOS = 600;
    private static final double KM_CON_SALTOS = 3;

    /** Un círculo que no se enseña: un sitio oculto, con el centro ya desplazado (no es el punto real), o una punta. */
    public record Zona(double latitud, double longitud, double distanciaKm) {
        boolean contiene(Punto p) {
            return Trazada.distanciaKm(latitud, longitud, p.latitud(), p.longitud()) <= distanciaKm;
        }

        /** Si ya tapa todo lo que hay alrededor de una punta y de las que se han juntado con ella. */
        boolean cubrePunta(Punto p) {
            return Trazada.distanciaKm(latitud, longitud, p.latitud(), p.longitud()) + OCULTO_EN_LAS_PUNTAS_KM + MISMA_PUNTA_KM <= distanciaKm;
        }

        /** Si la recta entre dos puntos pasa por dentro, aunque ninguno de los dos lo esté. */
        boolean laCruza(Punto a, Punto b) {
            // En un plano con el centro en la zona: a estas distancias da igual que la Tierra sea redonda
            double kmPorGrado = 111.195, kmPorGradoEste = kmPorGrado * Math.cos(Math.toRadians(latitud));
            double ax = (a.longitud() - longitud) * kmPorGradoEste, ay = (a.latitud() - latitud) * kmPorGrado;
            double dx = (b.longitud() - a.longitud()) * kmPorGradoEste, dy = (b.latitud() - a.latitud()) * kmPorGrado;
            double largo = dx * dx + dy * dy;
            double t = largo == 0 ? 0 : Math.clamp(-(ax * dx + ay * dy) / largo, 0, 1);
            return Math.hypot(ax + t * dx, ay + t * dy) <= distanciaKm;
        }
    }

    private RecorteRuta() {
    }

    /**
     * Mismo formato que {@link Trazada}. Vacío si no hay nada que enseñar.
     * @param circulo el que tapa una punta (ver {@link DesvioPuntas})
     */
    static String de(List<Punto> puntos, List<Zona> zonas, Function<Punto, Zona> circulo) {
        List<Punto> puntas = new ArrayList<>();
        int desde = puntosEnLaPunta(puntos, puntas);
        int hasta = puntos.size() - puntosEnLaPunta(puntos.reversed(), puntas);
        if (desde >= hasta || puntas.size() > MAX_PUNTAS) return "";

        // En toda la ruta y no solo al principio y al final: se puede volver a por algo, o no parar la grabación al llegar
        List<Zona> todas = new ArrayList<>(zonas);
        // Las que ya tapa un sitio oculto no llevan círculo: asomaría por fuera y daría más pistas que el sitio solo
        puntas.stream().filter(p -> zonas.stream().noneMatch(z -> z.cubrePunta(p))).forEach(p -> todas.add(circulo.apply(p)));

        List<Punto> visibles = new ArrayList<>(hasta - desde);
        double km = 0;
        Punto anterior = null;
        for (Punto p : puntos.subList(desde, hasta)) {
            boolean seVe = Trazada.conGps(p.latitud(), p.longitud()) && todas.stream().noneMatch(z -> z.contiene(p));
            // Lo oculto pasa a ser "sin GPS": la trazada ya corta la línea ahí
            visibles.add(seVe ? new Punto(p.latitud(), p.longitud(), 0) : new Punto(0, 0, 0));
            if (seVe && anterior != null
                    && !Trazada.haySalto(anterior.latitud(), anterior.longitud(), p.latitud(), p.longitud())) {
                km += Trazada.distanciaKm(anterior.latitud(), anterior.longitud(), p.latitud(), p.longitud());
            }
            anterior = seVe ? p : null;
        }
        if (km < MINIMO_VISIBLE_KM) return "";
        // Al quedarse con unos pocos puntos, la recta entre dos puede atajar por dentro de un círculo que la ruta rodeaba
        return Trazada.de(visibles, MAX_PUNTOS, (a, b) -> todas.stream().anyMatch(z -> z.laCruza(a, b)));
    }

    /**
     * Cuántos puntos hay hasta el primero que se aleja lo suficiente de la punta. En línea recta y no por metros
     * recorridos: parado en la puerta, el GPS baila y los 200 m se gastarían sin salir de casa.
     * Apunta en {@code puntas} todos los sitios donde pudo empezar la ruta: el primer punto y los dos lados de cada salto.
     */
    private static int puntosEnLaPunta(List<Punto> puntos, List<Punto> puntas) {
        int alejado = -1;
        double km = 0;
        Punto punta = null;
        Punto anterior = null;
        for (int i = 0; i < puntos.size() && puntas.size() <= MAX_PUNTAS; i++) {
            if (alejado >= 0 && i >= PUNTOS_CON_SALTOS && km >= KM_CON_SALTOS) break;
            Punto p = puntos.get(i);
            if (!Trazada.conGps(p.latitud(), p.longitud())) continue;
            double avance = anterior == null ? 0 : distanciaKm(anterior, p);
            // Más exigente que Trazada.haySalto: al arrancar, el GPS puede dar un primer punto a 300 m. Tras un salto
            // no se sabe cuál de los dos era la puerta: se empieza a contar otra vez y se tapan los dos
            if (anterior == null || avance > OCULTO_EN_LAS_PUNTAS_KM) {
                if (anterior != null) apuntar(puntas, anterior);
                apuntar(puntas, p);
                if (alejado < 0) punta = p;
            } else {
                km += avance;
                if (alejado < 0 && distanciaKm(punta, p) > OCULTO_EN_LAS_PUNTAS_KM) alejado = i;
            }
            anterior = p;
        }
        return alejado < 0 ? puntos.size() : alejado;
    }

    private static void apuntar(List<Punto> puntas, Punto p) {
        if (puntas.stream().noneMatch(otra -> distanciaKm(otra, p) < MISMA_PUNTA_KM)) puntas.add(p);
    }

    private static double distanciaKm(Punto a, Punto b) {
        return Trazada.distanciaKm(a.latitud(), a.longitud(), b.latitud(), b.longitud());
    }
}

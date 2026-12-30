package com.jaime.trackifybackend.DTO;

import com.jaime.trackifybackend.models.Ruta;

import java.util.List;
import java.util.function.ToDoubleFunction;

/**
 * Totales y récords del piloto calculados a partir de sus rutas
 * (los mismos que enseña el perfil de la app móvil).
 */
public record Estadisticas(
        int rutas,
        double distanciaKm,
        long segundos,
        long segundosTotales, // con las paradas
        double inclinacionMaxima,
        double inclinacionMaxIzquierda,
        double inclinacionMaxDerecha,
        double velocidadMaxima,
        Ruta rutaMayorIzquierda,
        Ruta rutaMayorDerecha,
        Ruta rutaMasLarga,
        Ruta rutaMasRapida,
        Ruta rutaMasTiempo // en marcha
) {
    public static Estadisticas de(List<Ruta> lista) {
        return new Estadisticas(
                lista.size(),
                lista.stream().mapToDouble(Ruta::getDistanciaKm).sum(),
                lista.stream().mapToLong(Ruta::getDuracionSegundos).sum(),
                lista.stream().mapToLong(Estadisticas::total).sum(),
                lista.stream().mapToDouble(r -> Math.abs(r.getInclinacionMaxima())).max().orElse(0),
                lista.stream().mapToDouble(Ruta::getInclinacionMaxIzquierda).max().orElse(0),
                lista.stream().mapToDouble(Ruta::getInclinacionMaxDerecha).max().orElse(0),
                lista.stream().mapToDouble(Ruta::getVelocidadMaxima).max().orElse(0),
                record(lista, Ruta::getInclinacionMaxIzquierda),
                record(lista, Ruta::getInclinacionMaxDerecha),
                record(lista, Ruta::getDistanciaKm),
                record(lista, Ruta::getVelocidadMaxima),
                record(lista, Ruta::getDuracionSegundos)
        );
    }

    /** Km de una salida normal; 0 sin rutas. */
    public double mediaKm() {
        return rutas == 0 ? 0 : distanciaKm / rutas;
    }

    /** Las rutas de antes de detectar las paradas no tienen total: cuentan lo que estuvieron en marcha. */
    private static long total(Ruta r) {
        return r.getDuracionTotalSegundos() == null ? r.getDuracionSegundos() : r.getDuracionTotalSegundos();
    }

    /** La ruta con el valor más alto (si empatan, la más reciente), o null si todas tienen 0. */
    private static Ruta record(List<Ruta> lista, ToDoubleFunction<Ruta> valor) {
        Ruta mejor = null;
        for (Ruta r : lista) {
            if (valor.applyAsDouble(r) > (mejor == null ? 0 : valor.applyAsDouble(mejor))) mejor = r;
        }
        return mejor;
    }
}

package com.jaime.trackifybackend.DTO;

import com.jaime.trackifybackend.models.Ruta;

import java.util.Comparator;
import java.util.List;

/**
 * Totales y récords del piloto calculados a partir de sus rutas
 * (los mismos que enseña el perfil de la app móvil).
 */
public record Estadisticas(
        int rutas,
        double distanciaKm,
        long segundos,
        double inclinacionMaxima,
        double inclinacionMaxIzquierda,
        double inclinacionMaxDerecha,
        double velocidadMaxima,
        Ruta rutaMayorTumbada,
        Ruta rutaMasLarga
) {
    public static Estadisticas de(List<Ruta> lista) {
        return new Estadisticas(
                lista.size(),
                lista.stream().mapToDouble(Ruta::getDistanciaKm).sum(),
                lista.stream().mapToLong(Ruta::getDuracionSegundos).sum(),
                lista.stream().mapToDouble(r -> Math.abs(r.getInclinacionMaxima())).max().orElse(0),
                lista.stream().mapToDouble(Ruta::getInclinacionMaxIzquierda).max().orElse(0),
                lista.stream().mapToDouble(Ruta::getInclinacionMaxDerecha).max().orElse(0),
                lista.stream().mapToDouble(Ruta::getVelocidadMaxima).max().orElse(0),
                lista.stream().max(Comparator.comparingDouble(r -> Math.abs(r.getInclinacionMaxima()))).orElse(null),
                lista.stream().max(Comparator.comparingDouble(Ruta::getDistanciaKm)).orElse(null)
        );
    }
}

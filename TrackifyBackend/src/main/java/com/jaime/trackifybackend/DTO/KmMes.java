package com.jaime.trackifybackend.DTO;

import com.jaime.trackifybackend.models.Ruta;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

/** Una barra de la gráfica del Panel: los km de un mes y su altura respecto al mes con más km. */
public record KmMes(String mes, String nombre, double km, long pct) {

    private static final Locale ES = Locale.of("es", "ES");

    /** Los últimos 12 meses, el actual al final (como la gráfica de Datos en la app). */
    public static List<KmMes> ultimos12(List<Ruta> rutas, LocalDate hoy) {
        List<YearMonth> meses = IntStream.rangeClosed(0, 11)
                .mapToObj(i -> YearMonth.from(hoy).minusMonths(11 - i)).toList();
        double[] km = meses.stream().mapToDouble(mes -> rutas.stream()
                .filter(r -> r.getFecha() != null && YearMonth.from(r.getFecha()).equals(mes))
                .mapToDouble(Ruta::getDistanciaKm).sum()).toArray();
        double max = IntStream.range(0, 12).mapToDouble(i -> km[i]).max().orElse(0);
        return IntStream.range(0, 12).mapToObj(i -> new KmMes(
                meses.get(i).getMonth().getDisplayName(TextStyle.SHORT, ES),
                meses.get(i).getMonth().getDisplayName(TextStyle.FULL, ES) + " de " + meses.get(i).getYear(),
                km[i],
                max == 0 ? 0 : Math.round(km[i] * 100 / max))).toList();
    }
}

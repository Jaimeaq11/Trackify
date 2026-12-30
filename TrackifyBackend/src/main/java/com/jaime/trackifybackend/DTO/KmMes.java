package com.jaime.trackifybackend.DTO;

import com.jaime.trackifybackend.models.Ruta;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/** Una barra de la gráfica del Panel: los km de un mes (o de un día) y su altura respecto a la más alta. */
public record KmMes(String mes, String nombre, double km, long pct) {

    private static final Locale ES = Locale.of("es", "ES");
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", ES);

    /**
     * Km de cada mes desde el primero con rutas (los 12 últimos como mucho), con el actual al final. Si solo hay rutas en
     * un mes, los de cada uno de sus días: una sola barra no diría nada. Igual que barrasKm() en la app.
     */
    public static List<KmMes> desdeLaPrimera(List<Ruta> rutas, LocalDate hoy) {
        List<Ruta> conFecha = rutas.stream().filter(r -> r.getFecha() != null).toList();
        List<YearMonth> meses = conFecha.stream().map(r -> YearMonth.from(r.getFecha())).distinct().sorted().toList();
        if (meses.isEmpty()) return List.of();
        if (meses.size() == 1) {
            YearMonth mes = meses.getFirst();
            return barras(Stream.iterate(mes.atDay(1), d -> !d.isAfter(mes.atEndOfMonth()), d -> d.plusDays(1)).toList(),
                    conFecha, Ruta::getFecha,
                    d -> d.getDayOfMonth() == 1 || d.getDayOfMonth() % 5 == 0 ? "" + d.getDayOfMonth() : "", DIA::format);
        }
        YearMonth ultimo = YearMonth.from(hoy);
        YearMonth primero = meses.getFirst().isBefore(ultimo.minusMonths(11)) ? ultimo.minusMonths(11) : meses.getFirst();
        return barras(Stream.iterate(primero, m -> !m.isAfter(ultimo), m -> m.plusMonths(1)).toList(),
                conFecha, r -> YearMonth.from(r.getFecha()),
                m -> m.getMonth().getDisplayName(TextStyle.SHORT, ES),
                m -> m.getMonth().getDisplayName(TextStyle.FULL, ES) + " de " + m.getYear());
    }

    private static <T> List<KmMes> barras(List<T> fechas, List<Ruta> rutas, Function<Ruta, T> fechaDe,
                                          Function<T, String> etiqueta, Function<T, String> nombre) {
        double[] km = fechas.stream().mapToDouble(f -> rutas.stream()
                .filter(r -> fechaDe.apply(r).equals(f)).mapToDouble(Ruta::getDistanciaKm).sum()).toArray();
        double max = Arrays.stream(km).max().orElse(0);
        return IntStream.range(0, km.length).mapToObj(i -> new KmMes(
                etiqueta.apply(fechas.get(i)), nombre.apply(fechas.get(i)), km[i],
                max == 0 ? 0 : Math.round(km[i] * 100 / max))).toList();
    }
}

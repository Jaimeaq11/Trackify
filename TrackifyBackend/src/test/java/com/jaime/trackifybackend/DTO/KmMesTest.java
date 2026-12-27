package com.jaime.trackifybackend.DTO;

import com.jaime.trackifybackend.models.Ruta;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Las barras de km por mes del Panel. */
class KmMesTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 27);

    private static Ruta ruta(String fecha, double km) {
        Ruta r = new Ruta();
        r.setFecha(fecha == null ? null : LocalDate.parse(fecha));
        r.setDistanciaKm(km);
        return r;
    }

    @Test
    void sonLosDoceUltimosMesesYElActualVaAlFinal() {
        List<KmMes> meses = KmMes.ultimos12(List.of(ruta("2026-12-01", 10), ruta("2026-12-20", 30), ruta("2026-01-31", 20)), HOY);

        assertThat(meses).hasSize(12);
        assertThat(meses.getFirst().nombre()).isEqualTo("enero de 2026");
        assertThat(meses.getFirst().km()).isEqualTo(20);
        assertThat(meses.getFirst().pct()).isEqualTo(50);
        assertThat(meses.getLast().mes()).isEqualTo("dic");
        assertThat(meses.getLast().km()).isEqualTo(40);
        assertThat(meses.getLast().pct()).isEqualTo(100);
    }

    @Test
    void lasRutasAntiguasOSinFechaNoCuentan() {
        List<KmMes> meses = KmMes.ultimos12(List.of(ruta("2025-12-31", 90), ruta(null, 50)), HOY);
        assertThat(meses).allMatch(m -> m.km() == 0 && m.pct() == 0);
    }
}

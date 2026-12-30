package com.jaime.trackifybackend.DTO;

import com.jaime.trackifybackend.models.Ruta;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Las barras de km del Panel. */
class KmMesTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 27);

    private static Ruta ruta(String fecha, double km) {
        Ruta r = new Ruta();
        r.setFecha(fecha == null ? null : LocalDate.parse(fecha));
        r.setDistanciaKm(km);
        return r;
    }

    @Test
    void vanDesdeElPrimerMesConRutasHastaElActual() {
        List<KmMes> meses = KmMes.desdeLaPrimera(List.of(ruta("2026-12-01", 10), ruta("2026-12-20", 30), ruta("2026-01-31", 20)), HOY);

        assertThat(meses).hasSize(12);
        assertThat(meses.getFirst().nombre()).isEqualTo("enero de 2026");
        assertThat(meses.getFirst().km()).isEqualTo(20);
        assertThat(meses.getFirst().pct()).isEqualTo(50);
        assertThat(meses.getLast().mes()).isEqualTo("dic");
        assertThat(meses.getLast().km()).isEqualTo(40);
        assertThat(meses.getLast().pct()).isEqualTo(100);
    }

    @Test
    void noSalenLosMesesDeAntesDeEmpezar() {
        List<KmMes> meses = KmMes.desdeLaPrimera(List.of(ruta("2026-10-05", 10), ruta("2026-12-20", 30)), HOY);
        assertThat(meses).extracting(KmMes::nombre)
                .containsExactly("octubre de 2026", "noviembre de 2026", "diciembre de 2026");
    }

    @Test
    void comoMuchoLosDoceUltimosMeses() {
        List<KmMes> meses = KmMes.desdeLaPrimera(List.of(ruta("2025-03-01", 90), ruta("2026-12-20", 30), ruta(null, 50)), HOY);
        assertThat(meses).hasSize(12);
        assertThat(meses.getFirst().nombre()).isEqualTo("enero de 2026");
        assertThat(meses.stream().mapToDouble(KmMes::km).sum()).isEqualTo(30);
    }

    @Test
    void conRutasEnUnSoloMesVaPorDias() {
        List<KmMes> dias = KmMes.desdeLaPrimera(List.of(ruta("2026-12-20", 30), ruta("2026-12-20", 10), ruta("2026-12-26", 20)), HOY);
        assertThat(dias).hasSize(31);
        assertThat(dias.get(19).nombre()).isEqualTo("20 de diciembre de 2026");
        assertThat(dias.get(19).km()).isEqualTo(40);
        assertThat(dias.get(25).pct()).isEqualTo(50);
        assertThat(dias.stream().map(KmMes::mes).filter(m -> !m.isEmpty())).containsExactly("1", "5", "10", "15", "20", "25", "30");
    }

    @Test
    void sinRutasConFechaNoHayBarras() {
        assertThat(KmMes.desdeLaPrimera(List.of(ruta(null, 50)), HOY)).isEmpty();
    }
}

package fr.ocrnative.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class HorlogeTest {

    @Test
    void la_date_du_jour_est_celle_de_paris_a_l_instant_present() {
        Horloge lendemainAParisMaisVeilleEnUtc = () -> Instant.parse("2026-12-17T23:30:00Z");

        assertThat(lendemainAParisMaisVeilleEnUtc.aujourdhui()).isEqualTo(LocalDate.of(2026, 12, 18));
    }

    @Test
    void le_jour_d_un_instant_est_celui_de_paris_ete_comme_hiver() {
        assertThat(Horloge.jourDe(Instant.parse("2026-06-30T22:30:00Z"))).isEqualTo(LocalDate.of(2026, 7, 1));
        assertThat(Horloge.jourDe(Instant.parse("2026-06-30T21:30:00Z"))).isEqualTo(LocalDate.of(2026, 6, 30));
    }
}

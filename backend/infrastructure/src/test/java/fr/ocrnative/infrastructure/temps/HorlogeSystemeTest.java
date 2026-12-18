package fr.ocrnative.infrastructure.temps;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class HorlogeSystemeTest {

    @Test
    void donne_la_date_du_jour_a_paris_et_non_en_utc() {
        Clock lendemainAParisMaisVeilleEnUtc = Clock.fixed(Instant.parse("2026-12-17T23:30:00Z"), ZoneOffset.UTC);

        assertThat(new HorlogeSysteme(lendemainAParisMaisVeilleEnUtc).aujourdhui()).isEqualTo(LocalDate.of(2026, 12, 18));
    }
}

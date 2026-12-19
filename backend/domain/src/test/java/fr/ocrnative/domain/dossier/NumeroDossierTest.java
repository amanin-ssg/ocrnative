package fr.ocrnative.domain.dossier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NumeroDossierTest {

    @Test
    void le_numero_s_ecrit_OCR_annee_compteur_sur_6_chiffres() {
        assertThat(new NumeroDossier(2026, 42).valeur()).isEqualTo("OCR-2026-000042");
        assertThat(new NumeroDossier(2026, 999_999).valeur()).isEqualTo("OCR-2026-999999");
    }

    @ParameterizedTest
    @CsvSource({"2026, 0", "2026, 1000000", "999, 1", "10000, 1"})
    void un_numero_hors_format_est_refuse(int annee, int sequence) {
        assertThatThrownBy(() -> new NumeroDossier(annee, sequence)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void le_numero_suivant_incremente_le_compteur_de_la_meme_annee() {
        assertThat(new NumeroDossier(2026, 41).suivant()).isEqualTo(new NumeroDossier(2026, 42));
    }

    @Test
    void le_premier_numero_d_une_annee_est_000001() {
        assertThat(NumeroDossier.premier(2027).valeur()).isEqualTo("OCR-2027-000001");
    }
}

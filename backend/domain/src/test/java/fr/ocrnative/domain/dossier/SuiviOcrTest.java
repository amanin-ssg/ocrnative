package fr.ocrnative.domain.dossier;

import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.ChampsLus;
import fr.ocrnative.domain.ocr.ValeurLue;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SuiviOcrTest {

    private static final Instant A_10H = Instant.parse("2026-12-20T09:00:00Z");
    private static final ValeurLue X = ValeurLue.lue("X");
    private static final ChampsLus CHAMPS = new ChampsLus(X, X, X, X, X, X);

    @Test
    void chaque_etat_donne_son_statut() {
        assertThat(new SuiviOcr.EnAttente(0, A_10H).statut()).isEqualTo(StatutDossier.SOUMIS);
        assertThat(new SuiviOcr.EnCours(1, A_10H).statut()).isEqualTo(StatutDossier.OCR_EN_COURS);
        assertThat(new SuiviOcr.Terminee(1, A_10H, A_10H, CHAMPS).statut()).isEqualTo(StatutDossier.OCR_TERMINE);
        assertThat(new SuiviOcr.EnEchec(1, A_10H, A_10H, CauseEchecOcr.DELAI_DEPASSE).statut())
                .isEqualTo(StatutDossier.OCR_ECHEC);
    }

    @Test
    void un_dossier_en_attente_n_a_pas_un_nombre_d_essais_negatif() {
        assertThatThrownBy(() -> new SuiviOcr.EnAttente(-1, A_10H)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void une_lecture_commencee_compte_au_moins_un_essai() {
        assertThatThrownBy(() -> new SuiviOcr.EnCours(0, A_10H)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SuiviOcr.Terminee(0, A_10H, A_10H, CHAMPS)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SuiviOcr.EnEchec(0, A_10H, A_10H, CauseEchecOcr.DELAI_DEPASSE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aucun_etat_n_accepte_de_valeur_nulle() {
        assertThatThrownBy(() -> new SuiviOcr.EnAttente(0, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new SuiviOcr.EnCours(1, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new SuiviOcr.Terminee(1, A_10H, A_10H, null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new SuiviOcr.EnEchec(1, A_10H, null, CauseEchecOcr.DELAI_DEPASSE))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new SuiviOcr.EnEchec(1, A_10H, A_10H, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void le_premier_essai_est_pret_a_l_instant_du_depot() {
        assertThat(SuiviOcr.premierEssai(A_10H)).isEqualTo(new SuiviOcr.EnAttente(0, A_10H));
    }

    @Test
    void les_regles_de_lecture_refusent_des_valeurs_incoherentes() {
        assertThatThrownBy(() -> new ReglesDeLecture(0, Duration.ofSeconds(10), Duration.ofMinutes(2)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("essais");
        assertThatThrownBy(() -> new ReglesDeLecture(3, Duration.ofSeconds(-1), Duration.ofMinutes(2)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("entre deux essais");
        assertThatThrownBy(() -> new ReglesDeLecture(3, Duration.ofSeconds(10), Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("abandon");
        assertThatThrownBy(() -> new ReglesDeLecture(3, null, Duration.ofMinutes(2))).isInstanceOf(NullPointerException.class);
        assertThat(new ReglesDeLecture(1, Duration.ZERO, Duration.ofSeconds(1)).essaisMax()).isEqualTo(1);
    }
}

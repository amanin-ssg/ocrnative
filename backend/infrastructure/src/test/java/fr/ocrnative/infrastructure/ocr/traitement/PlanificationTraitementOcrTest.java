package fr.ocrnative.infrastructure.ocr.traitement;

import fr.ocrnative.application.port.in.TransitionOcr;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class PlanificationTraitementOcrTest {

    private static final NumeroDossier NUMERO = new NumeroDossier(2026, 12);

    @Test
    void chaque_transition_est_journalisee_en_INFO_avec_numero_statut_essai_et_cause(CapturedOutput journal) {
        new PlanificationTraitementOcr(() -> List.of(
                new TransitionOcr(NUMERO, StatutDossier.OCR_EN_COURS, 2, Optional.empty()),
                new TransitionOcr(NUMERO, StatutDossier.SOUMIS, 2, Optional.of(CauseEchecOcr.DELAI_DEPASSE)))).unCycle();

        assertThat(journal.getOut())
                .containsPattern("INFO .*Lecture OCR : dossier OCR-2026-000012 OCR_EN_COURS, essai 2\\R")
                .containsPattern("INFO .*Lecture OCR : dossier OCR-2026-000012 SOUMIS, essai 2, cause DELAI_DEPASSE\\R");
    }

    @Test
    void une_anomalie_de_l_adaptateur_est_journalisee_en_WARN(CapturedOutput journal) {
        new PlanificationTraitementOcr(() -> List.of(new TransitionOcr(NUMERO, StatutDossier.SOUMIS, 1,
                Optional.of(CauseEchecOcr.FOURNISSEUR_INDISPONIBLE), Optional.of("IllegalStateException")))).unCycle();

        assertThat(journal.getOut()).containsPattern("WARN .*Lecture OCR : dossier OCR-2026-000012 SOUMIS, essai 1, "
                + "cause FOURNISSEUR_INDISPONIBLE, anomalie de l'adaptateur : IllegalStateException\\R");
    }

    @Test
    void un_cycle_en_echec_est_journalise_sans_son_message_et_n_arrete_pas_la_planification(CapturedOutput journal) {
        PlanificationTraitementOcr planification = new PlanificationTraitementOcr(() -> {
            throw new IllegalStateException("Dupont AB12CD345");
        });

        planification.unCycle();

        assertThat(journal.getOut()).contains("Lecture OCR : cycle interrompu (IllegalStateException)")
                .doesNotContain("Dupont", "AB12CD345");
    }
}

package fr.ocrnative.infrastructure.ocr.traitement;

import fr.ocrnative.application.port.in.ComparaisonEnregistree;
import fr.ocrnative.application.port.in.EvenementDeLecture;
import fr.ocrnative.application.port.in.TraiterDossiersEnAttente;
import fr.ocrnative.application.port.in.TransitionOcr;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class PlanificationTraitementOcrTest {

    private static final NumeroDossier NUMERO = new NumeroDossier(2026, 12);

    /** Traitement simulé qui annonce ses transitions au fil de l'eau, comme le vrai. */
    private static TraiterDossiersEnAttente emettant(EvenementDeLecture... transitions) {
        return aChaqueTransition -> {
            List.of(transitions).forEach(aChaqueTransition);
            return List.of(transitions);
        };
    }

    @Test
    void la_lecture_en_cours_est_journalisee_avant_la_fin_du_cycle(CapturedOutput journal) {
        String enCours = "Lecture OCR : dossier OCR-2026-000012 OCR_EN_COURS, essai 1";
        List<String> journalPendantLaLecture = new ArrayList<>();
        new PlanificationTraitementOcr(aChaqueTransition -> {
            TransitionOcr reservation = new TransitionOcr(NUMERO, StatutDossier.OCR_EN_COURS, 1, Optional.empty());
            aChaqueTransition.accept(reservation);
            journalPendantLaLecture.add(journal.getOut());
            TransitionOcr issue = new TransitionOcr(NUMERO, StatutDossier.OCR_TERMINE, 1, Optional.empty());
            aChaqueTransition.accept(issue);
            return List.of(reservation, issue);
        }).unCycle();

        assertThat(journalPendantLaLecture).singleElement().asString().contains(enCours).doesNotContain("OCR_TERMINE");
        assertThat(journal.getOut().indexOf(enCours))
                .isLessThan(journal.getOut().indexOf("Lecture OCR : dossier OCR-2026-000012 OCR_TERMINE, essai 1"));
    }

    @Test
    void chaque_transition_est_journalisee_en_INFO_avec_numero_statut_essai_et_cause(CapturedOutput journal) {
        new PlanificationTraitementOcr(emettant(
                new TransitionOcr(NUMERO, StatutDossier.OCR_EN_COURS, 2, Optional.empty()),
                new TransitionOcr(NUMERO, StatutDossier.SOUMIS, 2, Optional.of(CauseEchecOcr.DELAI_DEPASSE)))).unCycle();

        assertThat(journal.getOut())
                .containsPattern("INFO .*Lecture OCR : dossier OCR-2026-000012 OCR_EN_COURS, essai 2\\R")
                .containsPattern("INFO .*Lecture OCR : dossier OCR-2026-000012 SOUMIS, essai 2, cause DELAI_DEPASSE\\R");
    }

    @Test
    void une_comparaison_est_journalisee_en_INFO_avec_le_numero_et_le_nombre_d_erreurs_seulement(CapturedOutput journal) {
        new PlanificationTraitementOcr(emettant(
                new TransitionOcr(NUMERO, StatutDossier.OCR_TERMINE, 1, Optional.empty()),
                new ComparaisonEnregistree(NUMERO, 3),
                new ComparaisonEnregistree(new NumeroDossier(2026, 13), 0))).unCycle();

        assertThat(journal.getOut())
                .containsPattern("INFO .*Dossier OCR-2026-000012 comparé : 3 champ\\(s\\) en erreur\\R")
                .containsPattern("INFO .*Dossier OCR-2026-000013 comparé : 0 champ\\(s\\) en erreur\\R");
    }

    @Test
    void une_anomalie_de_l_adaptateur_est_journalisee_en_WARN(CapturedOutput journal) {
        new PlanificationTraitementOcr(emettant(new TransitionOcr(NUMERO, StatutDossier.SOUMIS, 1,
                Optional.of(CauseEchecOcr.FOURNISSEUR_INDISPONIBLE), Optional.of("IllegalStateException")))).unCycle();

        assertThat(journal.getOut()).containsPattern("WARN .*Lecture OCR : dossier OCR-2026-000012 SOUMIS, essai 1, "
                + "cause FOURNISSEUR_INDISPONIBLE, anomalie de l'adaptateur : IllegalStateException\\R");
    }

    @Test
    void un_cycle_en_echec_est_journalise_sans_son_message_et_n_arrete_pas_la_planification(CapturedOutput journal) {
        PlanificationTraitementOcr planification = new PlanificationTraitementOcr(aChaqueTransition -> {
            throw new IllegalStateException("Dupont AB12CD345");
        });

        planification.unCycle();

        assertThat(journal.getOut()).contains("Lecture OCR : cycle interrompu (IllegalStateException)")
                .doesNotContain("Dupont", "AB12CD345");
    }
}

package fr.ocrnative.infrastructure.dossier;

import fr.ocrnative.application.port.in.DetailDossier;
import fr.ocrnative.application.port.in.ResultatValidationDossier;
import fr.ocrnative.domain.decision.DecisionAgent;
import fr.ocrnative.domain.decision.OrigineValeur;
import fr.ocrnative.domain.decision.ValeurRetenue;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.saisie.Champ;
import fr.ocrnative.domain.saisie.CodeErreur;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/** US-12.2 (#134) : journal de la validation, sans aucune valeur. */
@ExtendWith(OutputCaptureExtension.class)
class JournalDesValidationsTest {

    private static final NumeroDossier NUMERO = new NumeroDossier(2026, 3);
    private static final List<DetailDossier.ChampSaisi> SAISIES = List.of(
            new DetailDossier.ChampSaisi(Champ.NOM_DE_NAISSANCE, "Dupont"),
            new DetailDossier.ChampSaisi(Champ.PRENOMS, "Marie, Louise"),
            new DetailDossier.ChampSaisi(Champ.DATE_DE_NAISSANCE, "14/07/1990"),
            new DetailDossier.ChampSaisi(Champ.LIEU_DE_NAISSANCE, "Lyon (69)"),
            new DetailDossier.ChampSaisi(Champ.NUMERO_DOCUMENT, "AB12CD345"),
            new DetailDossier.ChampSaisi(Champ.DATE_EXPIRATION, "03/05/2033"));
    private static final DetailDossier VALIDE = new DetailDossier(NUMERO, LocalDate.of(2026, 12, 19),
            StatutDossier.VALIDE, Optional.of(CauseEchecOcr.DOCUMENT_NON_RECONNU), TypeDocument.PNG, Optional.empty(),
            SAISIES, Optional.empty(), Optional.of(new DetailDossier.Validation(Instant.parse("2026-12-22T13:05:00Z"),
            List.of(new ValeurRetenue(Champ.NOM_DE_NAISSANCE, OrigineValeur.SAISIE, "Dupont", Optional.empty()),
                    new ValeurRetenue(Champ.PRENOMS, OrigineValeur.SAISIE, "Marie, Louise", Optional.empty()),
                    new ValeurRetenue(Champ.DATE_DE_NAISSANCE, OrigineValeur.SAISIE, "14/07/1990", Optional.empty()),
                    new ValeurRetenue(Champ.LIEU_DE_NAISSANCE, OrigineValeur.CORRECTION, "Lyon 3e (69)",
                            Optional.of("Lyon 3e (69)")),
                    new ValeurRetenue(Champ.NUMERO_DOCUMENT, OrigineValeur.LECTURE, "AB12CD845", Optional.empty()),
                    new ValeurRetenue(Champ.DATE_EXPIRATION, OrigineValeur.CORRECTION, "03/05/2034",
                            Optional.of("3/05/2034"))))));
    private static final DecisionAgent DECISION = new DecisionAgent(Map.of(), true);

    @Test
    void une_validation_est_journalisee_en_info_avec_ses_comptes_et_sans_aucune_valeur(CapturedOutput journal) {
        ResultatValidationDossier validee = new ResultatValidationDossier.Validee(VALIDE);

        assertThat(new JournalDesValidations((numero, decision) -> validee).valider(NUMERO, DECISION)).isSameAs(validee);

        assertThat(journal.getOut()).contains("INFO")
                .contains("Dossier OCR-2026-000003 validé : 2 correction(s), 1 lecture(s) retenue(s)")
                .doesNotContain("Dupont", "Marie", "Lyon", "AB12CD", "1990", "2033", "2034");
    }

    @Test
    void un_refus_n_est_pas_journalise_comme_une_validation(CapturedOutput journal) {
        ResultatValidationDossier refus = new ResultatValidationDossier.Refusee(List.of(
                new ErreurDeSaisie(Champ.CONTROLE_MANUEL, CodeErreur.CONTROLE_MANUEL_OBLIGATOIRE)));

        assertThat(new JournalDesValidations((numero, decision) -> refus).valider(NUMERO, DECISION)).isSameAs(refus);

        assertThat(journal.getOut()).doesNotContain("validé");
    }
}

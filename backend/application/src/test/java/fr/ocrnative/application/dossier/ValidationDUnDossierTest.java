package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.DetailDossier;
import fr.ocrnative.application.port.in.ResultatValidationDossier;
import fr.ocrnative.application.port.out.DetailsDossiers;
import fr.ocrnative.application.port.out.ValidationsDossiers;
import fr.ocrnative.domain.decision.Choix;
import fr.ocrnative.domain.decision.Correction;
import fr.ocrnative.domain.decision.DecisionAgent;
import fr.ocrnative.domain.decision.DossierADecider;
import fr.ocrnative.domain.decision.OrigineValeur;
import fr.ocrnative.domain.decision.ResultatDecision;
import fr.ocrnative.domain.decision.ValeurRetenue;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.saisie.Champ;
import fr.ocrnative.domain.saisie.CodeErreur;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** US-12.2 (#134) : orchestration de la validation, sans base. */
class ValidationDUnDossierTest {

    private static final NumeroDossier ECHEC = new NumeroDossier(2026, 1);
    private static final NumeroDossier DEJA_VALIDE = new NumeroDossier(2026, 5);
    private static final NumeroDossier INCONNU = new NumeroDossier(2026, 999);
    private static final Instant MAINTENANT = Instant.parse("2026-12-22T13:05:00Z");
    private static final Map<Champ, String> SAISIES = Map.of(
            Champ.NOM_DE_NAISSANCE, "Dupont",
            Champ.PRENOMS, "Marie, Louise",
            Champ.DATE_DE_NAISSANCE, "14/07/1990",
            Champ.LIEU_DE_NAISSANCE, "Lyon (69)",
            Champ.NUMERO_DOCUMENT, "AB12CD345",
            Champ.DATE_EXPIRATION, "03/05/2033");
    private static final DecisionAgent EXPIRATION_CORRIGEE = new DecisionAgent(Map.of(Champ.DATE_EXPIRATION,
            new Choix.Corriger(new Correction.Date(new SaisieDate("3", "05", "2034")))), true);

    /** Faux port : les dossiers à juger, les validations écrites, et un conflit simulable. */
    private final Map<NumeroDossier, DossierADecider> aDecider = new HashMap<>(Map.of(
            ECHEC, new DossierADecider(ECHEC, StatutDossier.OCR_ECHEC, LocalDate.of(2026, 12, 19), SAISIES,
                    Optional.empty()),
            DEJA_VALIDE, new DossierADecider(DEJA_VALIDE, StatutDossier.VALIDE, LocalDate.of(2026, 12, 19), SAISIES,
                    Optional.empty())));
    private final List<ResultatDecision.Acceptee> ecrites = new ArrayList<>();
    private final List<DossierADecider> lus = new ArrayList<>();
    private boolean conflit;

    private final ValidationsDossiers validations = new ValidationsDossiers() {
        @Override
        public Optional<DossierADecider> aDecider(NumeroDossier numero) {
            return Optional.ofNullable(aDecider.get(numero));
        }

        @Override
        public boolean enregistrer(DossierADecider lu, ResultatDecision.Acceptee validation) {
            if (conflit) {
                return false;
            }
            lus.add(lu);
            ecrites.add(validation);
            return true;
        }
    };

    /** Le détail relu après l'écriture, construit depuis la validation écrite. */
    private final DetailsDossiers details = numero -> ecrites.stream().filter(e -> e.numero().equals(numero))
            .findFirst().map(e -> new DetailDossier(numero, LocalDate.of(2026, 12, 19), StatutDossier.VALIDE,
                    Optional.of(CauseEchecOcr.DOCUMENT_NON_RECONNU), TypeDocument.PNG, Optional.empty(),
                    SAISIES.entrySet().stream().sorted(Map.Entry.comparingByKey())
                            .map(s -> new DetailDossier.ChampSaisi(s.getKey(), s.getValue())).toList(),
                    Optional.empty(), Optional.of(new DetailDossier.Validation(e.valideLe(), e.valeurs()))));

    private final ValidationDUnDossier validation = new ValidationDUnDossier(validations, details, () -> MAINTENANT);

    @Test
    void une_decision_recevable_est_enregistree_a_l_instant_de_l_horloge_puis_le_detail_est_relu() {
        ResultatValidationDossier resultat = validation.valider(ECHEC, EXPIRATION_CORRIGEE);

        assertThat(lus).containsExactly(aDecider.get(ECHEC));
        assertThat(ecrites).singleElement().satisfies(ecrite -> {
            assertThat(ecrite.numero()).isEqualTo(ECHEC);
            assertThat(ecrite.valideLe()).isEqualTo(MAINTENANT);
            assertThat(ecrite.valeurs()).extracting(ValeurRetenue::champ, ValeurRetenue::origine, ValeurRetenue::valeur)
                    .contains(tuple(Champ.DATE_EXPIRATION, OrigineValeur.CORRECTION, "03/05/2034"));
        });
        assertThat(resultat).isInstanceOfSatisfying(ResultatValidationDossier.Validee.class, validee -> {
            assertThat(validee.detail().statut()).isEqualTo(StatutDossier.VALIDE);
            assertThat(validee.detail().validation().orElseThrow().valideLe()).isEqualTo(MAINTENANT);
        });
    }

    @Test
    void une_decision_refusee_donne_ses_erreurs_et_n_ecrit_rien() {
        ResultatValidationDossier resultat = validation.valider(ECHEC, new DecisionAgent(Map.of(), false));

        assertThat(resultat).isEqualTo(new ResultatValidationDossier.Refusee(List.of(
                new ErreurDeSaisie(Champ.CONTROLE_MANUEL, CodeErreur.CONTROLE_MANUEL_OBLIGATOIRE))));
        assertThat(ecrites).isEmpty();
    }

    @Test
    void un_numero_inconnu_donne_un_dossier_inconnu_et_n_ecrit_rien() {
        assertThat(validation.valider(INCONNU, EXPIRATION_CORRIGEE))
                .isEqualTo(new ResultatValidationDossier.DossierInconnu());
        assertThat(ecrites).isEmpty();
    }

    @Test
    void un_dossier_deja_valide_n_est_pas_revalide() {
        assertThat(validation.valider(DEJA_VALIDE, EXPIRATION_CORRIGEE))
                .isEqualTo(new ResultatValidationDossier.NonValidable(CodeErreur.DOSSIER_DEJA_VALIDE));
        assertThat(ecrites).isEmpty();
    }

    @Test
    void une_validation_passee_entre_la_lecture_et_l_ecriture_donne_deja_valide() {
        conflit = true;

        assertThat(validation.valider(ECHEC, EXPIRATION_CORRIGEE))
                .isEqualTo(new ResultatValidationDossier.NonValidable(CodeErreur.DOSSIER_DEJA_VALIDE));
        assertThat(ecrites).isEmpty();
    }
}

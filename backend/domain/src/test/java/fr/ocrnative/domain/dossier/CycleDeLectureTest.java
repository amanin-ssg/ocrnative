package fr.ocrnative.domain.dossier;

import fr.ocrnative.domain.comparaison.Comparaison;
import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.ChampsLus;
import fr.ocrnative.domain.ocr.LectureOcr;
import fr.ocrnative.domain.ocr.ValeurLue;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Cycle de lecture automatique d'un dossier (US-8.1, #80) : SOUMIS → OCR_EN_COURS → OCR_TERMINE ou OCR_ECHEC.
 */
class CycleDeLectureTest {

    /** Contexte des critères d'acceptation : 3 essais au maximum, 10 s entre deux essais, abandon après 2 min. */
    private static final ReglesDeLecture REGLES = new ReglesDeLecture(3, Duration.ofSeconds(10), Duration.ofMinutes(2));

    private static final Instant DEPOT = Instant.parse("2026-12-20T08:59:00Z");
    private static final Instant A_10H = Instant.parse("2026-12-20T09:00:00Z");
    private static final ChampsLus CHAMPS = new ChampsLus(ValeurLue.lue("DUPONT"), ValeurLue.lue("HELENE, LOUISE"),
            ValeurLue.lue("14 07 1990"), ValeurLue.illisible(), ValeurLue.lue("AB12CD345"), ValeurLue.absente());

    private static Dossier dossier(SuiviOcr suivi) {
        IdentifiantDossier id = IdentifiantDossier.nouveau();
        PieceJointe piece = new PieceJointe(TypeDocument.PNG, 19_000, 1, new Empreinte("a".repeat(64)),
                new ReferenceStockage(id.valeur().toString()));
        return new Dossier(id, new NumeroDossier(2026, 7), LocalDate.of(2026, 12, 20), DossierTest.identite(), piece, suivi);
    }

    private static Dossier enLecture(int essai) {
        return dossier(new SuiviOcr.EnCours(essai, A_10H.minusSeconds(2)));
    }

    @Nested
    class Depot {

        @Test
        void un_dossier_depose_est_SOUMIS_sans_essai_et_pret_a_l_instant_du_depot() {
            Dossier dossier = Dossier.soumettre(IdentifiantDossier.nouveau(), new NumeroDossier(2026, 7), DEPOT,
                    DossierTest.identite(), dossier(SuiviOcr.premierEssai(DEPOT)).piece());

            assertThat(dossier.statut()).isEqualTo(StatutDossier.SOUMIS);
            assertThat(dossier.ocr()).isEqualTo(new SuiviOcr.EnAttente(0, DEPOT));
            assertThat(dossier.ocr().essais()).isZero();
        }

        @Test
        void le_jour_de_soumission_est_celui_de_paris() {
            Instant justeApresMinuitAParis = Instant.parse("2026-12-31T23:30:00Z");

            Dossier dossier = Dossier.soumettre(IdentifiantDossier.nouveau(), new NumeroDossier(2027, 1),
                    justeApresMinuitAParis, DossierTest.identite(), dossier(SuiviOcr.premierEssai(DEPOT)).piece());

            assertThat(dossier.soumisLe()).isEqualTo(LocalDate.of(2027, 1, 1));
        }
    }

    @Nested
    class CommencerLecture {

        @Test
        void un_dossier_SOUMIS_passe_en_lecture_avec_un_essai_de_plus_et_l_heure_de_debut() {
            Dossier enLecture = dossier(new SuiviOcr.EnAttente(1, A_10H)).commencerLecture(A_10H.plusSeconds(3));

            assertThat(enLecture.statut()).isEqualTo(StatutDossier.OCR_EN_COURS);
            assertThat(enLecture.ocr()).isEqualTo(new SuiviOcr.EnCours(2, A_10H.plusSeconds(3)));
        }

        @Test
        void le_reste_du_dossier_ne_change_pas() {
            Dossier soumis = dossier(SuiviOcr.premierEssai(DEPOT));

            Dossier enLecture = soumis.commencerLecture(A_10H);

            assertThat(enLecture.id()).isEqualTo(soumis.id());
            assertThat(enLecture.numero()).isEqualTo(soumis.numero());
            assertThat(enLecture.soumisLe()).isEqualTo(soumis.soumisLe());
            assertThat(enLecture.identite()).isEqualTo(soumis.identite());
            assertThat(enLecture.piece()).isEqualTo(soumis.piece());
        }

        @Test
        void un_dossier_ne_peut_pas_etre_lu_avant_sa_prochaine_tentative() {
            Dossier soumis = dossier(new SuiviOcr.EnAttente(1, A_10H.plusSeconds(10)));

            assertThatThrownBy(() -> soumis.commencerLecture(A_10H.plusSeconds(9)))
                    .isInstanceOf(TransitionOcrRefusee.class)
                    .hasMessageContaining("OCR-2026-000007");
            assertThat(soumis.commencerLecture(A_10H.plusSeconds(10)).statut()).isEqualTo(StatutDossier.OCR_EN_COURS);
        }
    }

    @Nested
    class EnregistrerLecture {

        @Test
        void lecture_reussie_le_dossier_est_OCR_TERMINE_apres_1_essai_avec_les_6_valeurs() {
            Dossier lu = dossier(SuiviOcr.premierEssai(DEPOT))
                    .commencerLecture(A_10H)
                    .enregistrerLecture(new LectureOcr.Reussie(CHAMPS), A_10H.plusSeconds(2), REGLES);

            assertThat(lu.statut()).isEqualTo(StatutDossier.OCR_TERMINE);
            assertThat(lu.ocr()).isEqualTo(new SuiviOcr.Terminee(1, A_10H, A_10H.plusSeconds(2), CHAMPS));
            assertThat(lu.ocr().essais()).isEqualTo(1);
        }

        @ParameterizedTest
        @EnumSource(value = CauseEchecOcr.class, names = {"FOURNISSEUR_INDISPONIBLE", "DELAI_DEPASSE"})
        void echec_temporaire_avec_essais_restants_le_dossier_redevient_SOUMIS_10_s_plus_tard(CauseEchecOcr cause) {
            Dossier relance = enLecture(1).enregistrerLecture(new LectureOcr.Echouee(cause), A_10H, REGLES);

            assertThat(relance.statut()).isEqualTo(StatutDossier.SOUMIS);
            assertThat(relance.ocr()).isEqualTo(new SuiviOcr.EnAttente(1, Instant.parse("2026-12-20T09:00:10Z")));
        }

        @Test
        void echec_temporaire_au_2e_essai_le_dossier_est_encore_relance() {
            Dossier relance = enLecture(2).enregistrerLecture(
                    new LectureOcr.Echouee(CauseEchecOcr.FOURNISSEUR_INDISPONIBLE), A_10H, REGLES);

            assertThat(relance.ocr()).isEqualTo(new SuiviOcr.EnAttente(2, A_10H.plusSeconds(10)));
        }

        @ParameterizedTest
        @EnumSource(value = CauseEchecOcr.class, names = {"FOURNISSEUR_INDISPONIBLE", "DELAI_DEPASSE"})
        void essais_epuises_le_dossier_est_OCR_ECHEC_avec_la_derniere_cause_et_3_essais(CauseEchecOcr cause) {
            Dossier echoue = enLecture(3).enregistrerLecture(new LectureOcr.Echouee(cause), A_10H, REGLES);

            assertThat(echoue.statut()).isEqualTo(StatutDossier.OCR_ECHEC);
            assertThat(echoue.ocr()).isEqualTo(new SuiviOcr.EnEchec(3, A_10H.minusSeconds(2), A_10H, cause));
        }

        @Test
        void echec_definitif_le_dossier_est_OCR_ECHEC_des_le_premier_essai() {
            Dossier echoue = enLecture(1).enregistrerLecture(
                    new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU), A_10H, REGLES);

            assertThat(echoue.statut()).isEqualTo(StatutDossier.OCR_ECHEC);
            assertThat(echoue.ocr()).isEqualTo(
                    new SuiviOcr.EnEchec(1, A_10H.minusSeconds(2), A_10H, CauseEchecOcr.DOCUMENT_NON_RECONNU));
        }

        @ParameterizedTest(name = "{0} essai(s) au maximum : relance après l''essai {1} ? {2}")
        @CsvSource({"1, 1, false", "2, 1, true", "2, 2, false", "5, 4, true", "5, 5, false"})
        void le_nombre_maximal_d_essais_vient_des_regles(int essaisMax, int essai, boolean relance) {
            ReglesDeLecture regles = new ReglesDeLecture(essaisMax, Duration.ofSeconds(10), Duration.ofMinutes(2));

            Dossier apres = enLecture(essai).enregistrerLecture(
                    new LectureOcr.Echouee(CauseEchecOcr.DELAI_DEPASSE), A_10H, regles);

            assertThat(apres.statut()).isEqualTo(relance ? StatutDossier.SOUMIS : StatutDossier.OCR_ECHEC);
        }
    }

    @Nested
    class Abandonner {

        private Dossier enLectureDepuis(Duration duree, int essai) {
            return dossier(new SuiviOcr.EnCours(essai, A_10H.minus(duree)));
        }

        @Test
        void une_lecture_en_cours_depuis_3_min_est_abandonnee_et_relancee_pour_un_2e_essai() {
            Dossier relance = enLectureDepuis(Duration.ofMinutes(3), 1).abandonner(A_10H, REGLES);

            assertThat(relance.statut()).isEqualTo(StatutDossier.SOUMIS);
            assertThat(relance.ocr()).isEqualTo(new SuiviOcr.EnAttente(1, A_10H.plusSeconds(10)));
            assertThat(relance.commencerLecture(A_10H.plusSeconds(10)).ocr().essais()).isEqualTo(2);
        }

        @Test
        void une_lecture_abandonnee_au_dernier_essai_passe_en_OCR_ECHEC_pour_DELAI_DEPASSE() {
            Dossier echoue = enLectureDepuis(Duration.ofMinutes(3), 3).abandonner(A_10H, REGLES);

            assertThat(echoue.ocr()).isEqualTo(
                    new SuiviOcr.EnEchec(3, A_10H.minusSeconds(180), A_10H, CauseEchecOcr.DELAI_DEPASSE));
        }

        @ParameterizedTest
        @CsvSource({"PT1M", "PT2M"})
        void une_lecture_en_cours_depuis_au_plus_le_delai_d_abandon_n_est_pas_abandonnee(Duration duree) {
            Dossier enCours = enLectureDepuis(duree, 1);

            assertThatThrownBy(() -> enCours.abandonner(A_10H, REGLES)).isInstanceOf(TransitionOcrRefusee.class);
        }

        @Test
        void le_delai_d_abandon_vient_des_regles() {
            ReglesDeLecture regles = new ReglesDeLecture(3, Duration.ofSeconds(10), Duration.ofSeconds(30));

            assertThat(enLectureDepuis(Duration.ofSeconds(31), 1).abandonner(A_10H, regles).statut())
                    .isEqualTo(StatutDossier.SOUMIS);
        }
    }

    /** US-9.3 (#94) : un dossier OCR_TERMINE a toujours sa comparaison, les autres n'en ont pas. */
    @Nested
    class ComparaisonALaFinDeLaLecture {

        @Test
        void un_dossier_OCR_TERMINE_compare_son_identite_declaree_aux_valeurs_lues() {
            Dossier termine = enLecture(1).enregistrerLecture(new LectureOcr.Reussie(CHAMPS), A_10H, REGLES);

            ComparaisonIdentite comparaison = termine.comparer().orElseThrow();

            assertThat(comparaison).isEqualTo(Comparaison.de(termine.identite(), CHAMPS));
            assertThat(comparaison.nombreDErreurs()).isEqualTo(3);
        }

        @Test
        void un_dossier_qui_n_est_pas_OCR_TERMINE_n_a_pas_de_comparaison() {
            assertThat(dossier(SuiviOcr.premierEssai(DEPOT)).comparer()).isEmpty();
            assertThat(enLecture(1).comparer()).isEmpty();
            assertThat(dossier(new SuiviOcr.EnEchec(1, A_10H, A_10H.plusSeconds(2), CauseEchecOcr.DOCUMENT_NON_RECONNU))
                    .comparer()).isEmpty();
        }
    }

    @Nested
    class TransitionsInterdites {

        private final Dossier soumis = dossier(SuiviOcr.premierEssai(DEPOT));
        private final Dossier enCours = enLecture(1);
        private final Dossier termine = dossier(new SuiviOcr.Terminee(1, A_10H, A_10H.plusSeconds(2), CHAMPS));
        private final Dossier echoue = dossier(
                new SuiviOcr.EnEchec(1, A_10H, A_10H.plusSeconds(2), CauseEchecOcr.DOCUMENT_NON_RECONNU));
        private final LectureOcr reussie = new LectureOcr.Reussie(CHAMPS);

        @Test
        void un_dossier_OCR_TERMINE_ne_peut_pas_etre_relu() {
            assertThatThrownBy(() -> termine.commencerLecture(A_10H))
                    .isInstanceOf(TransitionOcrRefusee.class)
                    .hasMessage("Transition refusée pour le dossier OCR-2026-000007 : commencer la lecture depuis OCR_TERMINE");
        }

        @Test
        void un_dossier_OCR_ECHEC_ou_deja_en_lecture_ne_peut_pas_commencer_une_lecture() {
            assertThatThrownBy(() -> echoue.commencerLecture(A_10H)).isInstanceOf(TransitionOcrRefusee.class);
            assertThatThrownBy(() -> enCours.commencerLecture(A_10H)).isInstanceOf(TransitionOcrRefusee.class);
        }

        @Test
        void seul_un_dossier_en_lecture_peut_enregistrer_une_lecture() {
            assertThatThrownBy(() -> soumis.enregistrerLecture(reussie, A_10H, REGLES)).isInstanceOf(TransitionOcrRefusee.class);
            assertThatThrownBy(() -> termine.enregistrerLecture(reussie, A_10H, REGLES)).isInstanceOf(TransitionOcrRefusee.class);
            assertThatThrownBy(() -> echoue.enregistrerLecture(reussie, A_10H, REGLES)).isInstanceOf(TransitionOcrRefusee.class);
        }

        @Test
        void seul_un_dossier_en_lecture_peut_etre_abandonne() {
            Instant bienPlusTard = A_10H.plus(Duration.ofHours(1));

            assertThatThrownBy(() -> soumis.abandonner(bienPlusTard, REGLES)).isInstanceOf(TransitionOcrRefusee.class);
            assertThatThrownBy(() -> termine.abandonner(bienPlusTard, REGLES)).isInstanceOf(TransitionOcrRefusee.class);
            assertThatThrownBy(() -> echoue.abandonner(bienPlusTard, REGLES)).isInstanceOf(TransitionOcrRefusee.class);
        }

        @Test
        void une_transition_refusee_est_une_erreur_d_etat() {
            assertThatThrownBy(() -> termine.commencerLecture(A_10H)).isInstanceOf(IllegalStateException.class);
        }
    }
}

package fr.ocrnative.application.dossier;

import fr.ocrnative.application.port.in.ComparaisonEnregistree;
import fr.ocrnative.application.port.in.EvenementDeLecture;
import fr.ocrnative.application.port.in.TransitionOcr;
import fr.ocrnative.application.port.out.OcrProvider;
import fr.ocrnative.domain.Horloge;
import fr.ocrnative.domain.comparaison.Comparaison;
import fr.ocrnative.domain.dossier.Dossier;
import fr.ocrnative.domain.dossier.Empreinte;
import fr.ocrnative.domain.dossier.IdentifiantDossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.PieceJointe;
import fr.ocrnative.domain.dossier.ReferenceStockage;
import fr.ocrnative.domain.dossier.ReglesDeLecture;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.SuiviOcr;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.identite.IdentiteDeclaree;
import fr.ocrnative.domain.identite.ResultatValidation;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.identite.SaisieIdentite;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.ChampsLus;
import fr.ocrnative.domain.ocr.DocumentALire;
import fr.ocrnative.domain.ocr.LectureOcr;
import fr.ocrnative.domain.ocr.ValeurLue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Cas d'usage TraiterDossiersEnAttente (US-8.2, #81) : faux en mémoire et horloge figée.
 */
class TraitementDesDossiersEnAttenteTest {

    private static final Instant A_10H = Instant.parse("2026-12-20T09:00:00Z");
    private static final ReglesDeLecture REGLES = new ReglesDeLecture(3, Duration.ofSeconds(10), Duration.ofMinutes(2));
    private static final ChampsLus CHAMPS = new ChampsLus(ValeurLue.lue("DUPONT"), ValeurLue.lue("HELENE, LOUISE"),
            ValeurLue.lue("14 07 1990"), ValeurLue.lue("LYON (69)"), ValeurLue.lue("AB12CD345"), ValeurLue.lue("03 05 2033"));
    private static final LectureOcr REUSSIE = new LectureOcr.Reussie(CHAMPS);

    private final DossiersEnMemoire dossiers = new DossiersEnMemoire();
    private final StockageEnMemoire stockage = new StockageEnMemoire();
    /** Documents envoyés au fournisseur, dans l'ordre. */
    private final List<DocumentALire> lus = new ArrayList<>();
    private Function<DocumentALire, LectureOcr> fournisseur = document -> REUSSIE;
    private final OcrProvider ocr = document -> {
        lus.add(document);
        return fournisseur.apply(document);
    };

    /** Horloge du test : figée, sauf quand un fournisseur simulé la fait avancer. */
    private Instant maintenant = A_10H;

    @AfterEach
    void effacerLInterruption() {
        Thread.interrupted();
    }

    private TraitementDesDossiersEnAttente traitement(int lot) {
        return new TraitementDesDossiersEnAttente(dossiers, stockage, ocr, () -> maintenant, REGLES, lot);
    }

    private static IdentiteDeclaree identite() {
        SaisieIdentite saisie = new SaisieIdentite("Dupont", null, "Hélène, Louise", new SaisieDate("14", "07", "1990"),
                "Lyon (69)", "AB12CD345", new SaisieDate("03", "05", "2033"));
        return ((ResultatValidation.Valide) IdentiteDeclaree.valider(saisie, () -> A_10H)).identite();
    }

    /** Dossier enregistré avec le suivi donné ; sa pièce PNG, stockée, contient le numéro de séquence. */
    private Dossier dossier(SuiviOcr suivi) {
        IdentifiantDossier id = IdentifiantDossier.nouveau();
        NumeroDossier numero = dossiers.prochainNumero(2026);
        ReferenceStockage reference = stockage.stocker(id, TypeDocument.PNG, new byte[]{(byte) numero.sequence()});
        PieceJointe piece = new PieceJointe(TypeDocument.PNG, 1, 1, new Empreinte("a".repeat(64)), reference);
        Dossier dossier = new Dossier(id, numero, Horloge.jourDe(A_10H),
                identite(), piece, suivi);
        dossiers.enregistrer(dossier);
        return dossier;
    }

    private Dossier pret() {
        return dossier(new SuiviOcr.EnAttente(0, A_10H.minusSeconds(60 - dossiers.enregistres.size())));
    }

    private Dossier enBase(Dossier dossier) {
        return dossiers.parNumero(dossier.numero()).orElseThrow();
    }

    private static int sequenceLue(DocumentALire document) {
        return document.contenu()[0];
    }

    @Test
    void un_cycle_lit_les_dossiers_prets_et_les_passe_en_OCR_TERMINE_avec_leurs_valeurs() {
        Dossier premier = pret();
        Dossier second = pret();

        List<EvenementDeLecture> transitions = traitement(5).traiterUnCycle();

        assertThat(enBase(premier).ocr()).isEqualTo(new SuiviOcr.Terminee(1, A_10H, A_10H, CHAMPS));
        assertThat(enBase(second).ocr()).isEqualTo(new SuiviOcr.Terminee(1, A_10H, A_10H, CHAMPS));
        assertThat(transitions).containsExactly(
                new TransitionOcr(premier.numero(), StatutDossier.OCR_EN_COURS, 1, Optional.empty()),
                new TransitionOcr(premier.numero(), StatutDossier.OCR_TERMINE, 1, Optional.empty()),
                new ComparaisonEnregistree(premier.numero(), 0),
                new TransitionOcr(second.numero(), StatutDossier.OCR_EN_COURS, 1, Optional.empty()),
                new TransitionOcr(second.numero(), StatutDossier.OCR_TERMINE, 1, Optional.empty()),
                new ComparaisonEnregistree(second.numero(), 0));
    }

    @Test
    void une_lecture_reussie_est_enregistree_avec_sa_comparaison() {
        Dossier dossier = pret();
        ChampsLus ecarts = new ChampsLus(ValeurLue.lue("DUPONT"), ValeurLue.lue("MARIE"), ValeurLue.lue("14 07 1990"),
                ValeurLue.illisible(), ValeurLue.lue("AB12CD845"), ValeurLue.lue("03 05 2033"));
        fournisseur = document -> new LectureOcr.Reussie(ecarts);

        List<EvenementDeLecture> evenements = traitement(5).traiterUnCycle();

        assertThat(dossiers.comparaisonDe(dossier.numero())).contains(Comparaison.de(dossier.identite(), ecarts));
        assertThat(evenements).last().isEqualTo(new ComparaisonEnregistree(dossier.numero(), 3));
    }

    @Test
    void une_lecture_en_echec_n_a_pas_de_comparaison() {
        Dossier dossier = pret();
        fournisseur = document -> new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU);

        List<EvenementDeLecture> evenements = traitement(5).traiterUnCycle();

        assertThat(enBase(dossier).statut()).isEqualTo(StatutDossier.OCR_ECHEC);
        assertThat(dossiers.comparaisonDe(dossier.numero())).isEmpty();
        assertThat(evenements).hasOnlyElementsOfType(TransitionOcr.class);
    }

    @Test
    void une_relance_n_a_pas_de_comparaison() {
        Dossier dossier = pret();
        fournisseur = document -> new LectureOcr.Echouee(CauseEchecOcr.FOURNISSEUR_INDISPONIBLE);

        traitement(5).traiterUnCycle();

        assertThat(enBase(dossier).statut()).isEqualTo(StatutDossier.SOUMIS);
        assertThat(dossiers.comparaisonDe(dossier.numero())).isEmpty();
    }

    @Test
    void un_dossier_lu_avant_la_comparaison_est_compare_au_cycle_suivant_sans_etre_relu() {
        Dossier luAvant = dossier(new SuiviOcr.Terminee(1, A_10H.minusSeconds(60), A_10H.minusSeconds(58), CHAMPS));
        Dossier pret = pret();
        List<EvenementDeLecture> annoncees = new ArrayList<>();
        List<List<EvenementDeLecture>> annonceesAvantLaLecture = new ArrayList<>();
        fournisseur = document -> {
            annonceesAvantLaLecture.add(List.copyOf(annoncees));
            return REUSSIE;
        };

        traitement(5).traiterUnCycle(annoncees::add);

        assertThat(dossiers.comparaisonDe(luAvant.numero())).contains(Comparaison.de(luAvant.identite(), CHAMPS));
        assertThat(enBase(luAvant).ocr()).isEqualTo(luAvant.ocr());
        assertThat(lus).extracting(TraitementDesDossiersEnAttenteTest::sequenceLue).containsExactly(pret.numero().sequence());
        assertThat(annonceesAvantLaLecture.getFirst()).containsExactly(new ComparaisonEnregistree(luAvant.numero(), 0),
                new TransitionOcr(pret.numero(), StatutDossier.OCR_EN_COURS, 1, Optional.empty()));
    }

    @Test
    void le_rattrapage_compare_au_plus_un_lot_par_cycle() {
        for (int i = 0; i < 3; i++) {
            dossier(new SuiviOcr.Terminee(1, A_10H.minusSeconds(60), A_10H.minusSeconds(58), CHAMPS));
        }

        List<EvenementDeLecture> evenements = traitement(2).traiterUnCycle();

        assertThat(evenements).hasSize(2).hasOnlyElementsOfType(ComparaisonEnregistree.class);
        assertThat(dossiers.terminesSansComparaison(5)).hasSize(1);
    }

    @Test
    void un_dossier_deja_compare_n_est_pas_rattrape() {
        dossier(new SuiviOcr.EnAttente(0, A_10H.minusSeconds(60)));
        traitement(5).traiterUnCycle();

        assertThat(traitement(5).traiterUnCycle()).isEmpty();
    }

    @Test
    void chaque_dossier_du_lot_est_reserve_au_moment_ou_sa_lecture_commence() {
        Dossier premier = pret();
        Dossier second = pret();
        fournisseur = document -> {
            maintenant = maintenant.plusSeconds(30);
            return REUSSIE;
        };

        traitement(5).traiterUnCycle();

        assertThat(enBase(premier).ocr()).isEqualTo(new SuiviOcr.Terminee(1, A_10H, A_10H.plusSeconds(30), CHAMPS));
        assertThat(enBase(second).ocr())
                .isEqualTo(new SuiviOcr.Terminee(1, A_10H.plusSeconds(30), A_10H.plusSeconds(60), CHAMPS));
    }

    @Test
    void une_interruption_arrete_le_cycle_avant_la_lecture_suivante() {
        Dossier premier = pret();
        Dossier second = pret();
        fournisseur = document -> {
            Thread.currentThread().interrupt();
            return REUSSIE;
        };

        traitement(5).traiterUnCycle();

        assertThat(enBase(premier).statut()).isEqualTo(StatutDossier.OCR_TERMINE);
        assertThat(enBase(second)).isEqualTo(second);
        assertThat(lus).hasSize(1);
    }

    @Test
    void la_reservation_est_annoncee_avant_la_lecture_et_l_issue_apres() {
        Dossier dossier = pret();
        List<EvenementDeLecture> annoncees = new ArrayList<>();
        List<List<EvenementDeLecture>> annonceesPendantLaLecture = new ArrayList<>();
        fournisseur = document -> {
            annonceesPendantLaLecture.add(List.copyOf(annoncees));
            return REUSSIE;
        };

        List<EvenementDeLecture> transitions = traitement(5).traiterUnCycle(annoncees::add);

        assertThat(annonceesPendantLaLecture).containsExactly(
                List.of(new TransitionOcr(dossier.numero(), StatutDossier.OCR_EN_COURS, 1, Optional.empty())));
        assertThat(annoncees).isEqualTo(transitions).hasSize(3);
    }

    @Test
    void un_abandon_est_annonce_avant_les_lectures_du_cycle() {
        Dossier perdue = dossier(new SuiviOcr.EnCours(1, A_10H.minus(Duration.ofMinutes(3))));
        pret();
        List<EvenementDeLecture> annoncees = new ArrayList<>();
        List<Integer> annonceesAvantLaLecture = new ArrayList<>();
        fournisseur = document -> {
            annonceesAvantLaLecture.add(annoncees.size());
            return REUSSIE;
        };

        traitement(5).traiterUnCycle(annoncees::add);

        assertThat(annonceesAvantLaLecture).containsExactly(2);
        assertThat(annoncees.getFirst().numero()).isEqualTo(perdue.numero());
    }

    @Test
    void le_fournisseur_recoit_le_type_et_le_contenu_de_la_piece_stockee() {
        Dossier dossier = pret();

        traitement(5).traiterUnCycle();

        assertThat(lus).containsExactly(new DocumentALire(TypeDocument.PNG, new byte[]{(byte) dossier.numero().sequence()}));
    }

    @Test
    void un_dossier_pas_encore_pret_attend_sans_appel_au_fournisseur() {
        Dossier dansCinqSecondes = dossier(new SuiviOcr.EnAttente(1, A_10H.plusSeconds(5)));

        List<EvenementDeLecture> transitions = traitement(5).traiterUnCycle();

        assertThat(enBase(dansCinqSecondes)).isEqualTo(dansCinqSecondes);
        assertThat(lus).isEmpty();
        assertThat(transitions).isEmpty();
    }

    @Test
    void un_cycle_lit_au_plus_un_lot_les_plus_anciens_d_abord() {
        List<Dossier> prets = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            prets.add(pret());
        }

        traitement(5).traiterUnCycle();

        assertThat(lus).extracting(TraitementDesDossiersEnAttenteTest::sequenceLue)
                .containsExactly(1, 2, 3, 4, 5);
        assertThat(enBase(prets.get(5)).statut()).isEqualTo(StatutDossier.SOUMIS);
        assertThat(enBase(prets.get(6)).statut()).isEqualTo(StatutDossier.SOUMIS);
    }

    @Test
    void une_piece_introuvable_met_le_dossier_en_OCR_ECHEC_sans_appel_au_fournisseur() {
        Dossier dossier = pret();
        stockage.supprimer(dossier.piece().reference());

        List<EvenementDeLecture> transitions = traitement(5).traiterUnCycle();

        assertThat(enBase(dossier).ocr()).isEqualTo(new SuiviOcr.EnEchec(1, A_10H, A_10H, CauseEchecOcr.PIECE_INTROUVABLE));
        assertThat(lus).isEmpty();
        assertThat(transitions).last().isEqualTo(new TransitionOcr(dossier.numero(), StatutDossier.OCR_ECHEC, 1,
                Optional.of(CauseEchecOcr.PIECE_INTROUVABLE)));
    }

    @Test
    void un_adaptateur_qui_leve_une_exception_ne_bloque_pas_le_cycle() {
        Dossier premier = pret();
        Dossier second = pret();
        fournisseur = document -> {
            if (sequenceLue(document) == premier.numero().sequence()) {
                throw new IllegalStateException("panne inattendue de l'adaptateur");
            }
            return REUSSIE;
        };

        List<EvenementDeLecture> transitions = traitement(5).traiterUnCycle();

        assertThat(enBase(premier).ocr()).isEqualTo(new SuiviOcr.EnAttente(1, A_10H.plusSeconds(10)));
        assertThat(enBase(second).statut()).isEqualTo(StatutDossier.OCR_TERMINE);
        assertThat(transitions).contains(new TransitionOcr(premier.numero(), StatutDossier.SOUMIS, 1,
                Optional.of(CauseEchecOcr.FOURNISSEUR_INDISPONIBLE), Optional.of("IllegalStateException")));
    }

    @Test
    void un_adaptateur_qui_ne_renvoie_rien_compte_comme_fournisseur_indisponible() {
        Dossier dossier = pret();
        fournisseur = document -> null;

        List<EvenementDeLecture> transitions = traitement(5).traiterUnCycle();

        assertThat(enBase(dossier).ocr()).isEqualTo(new SuiviOcr.EnAttente(1, A_10H.plusSeconds(10)));
        assertThat(transitions).last().isInstanceOfSatisfying(TransitionOcr.class,
                transition -> assertThat(transition.anomalie()).contains("réponse vide"));
    }

    @Test
    void un_echec_definitif_du_fournisseur_met_le_dossier_en_OCR_ECHEC() {
        Dossier dossier = pret();
        fournisseur = document -> new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU);

        traitement(5).traiterUnCycle();

        assertThat(enBase(dossier).ocr()).isEqualTo(new SuiviOcr.EnEchec(1, A_10H, A_10H, CauseEchecOcr.DOCUMENT_NON_RECONNU));
    }

    @Test
    void une_lecture_perdue_depuis_plus_que_le_delai_d_abandon_est_relancee_plus_tard() {
        Dossier perdue = dossier(new SuiviOcr.EnCours(1, A_10H.minus(Duration.ofMinutes(3))));
        Dossier recente = dossier(new SuiviOcr.EnCours(1, A_10H.minus(Duration.ofMinutes(1))));

        List<EvenementDeLecture> transitions = traitement(5).traiterUnCycle();

        assertThat(enBase(perdue).ocr()).isEqualTo(new SuiviOcr.EnAttente(1, A_10H.plusSeconds(10)));
        assertThat(enBase(recente)).isEqualTo(recente);
        assertThat(lus).isEmpty();
        assertThat(transitions).containsExactly(new TransitionOcr(perdue.numero(), StatutDossier.SOUMIS, 1,
                Optional.of(CauseEchecOcr.DELAI_DEPASSE)));
    }

    @Test
    void une_lecture_perdue_au_dernier_essai_passe_en_OCR_ECHEC() {
        Dossier perdue = dossier(new SuiviOcr.EnCours(3, A_10H.minus(Duration.ofMinutes(3))));

        traitement(5).traiterUnCycle();

        assertThat(enBase(perdue).ocr()).isEqualTo(
                new SuiviOcr.EnEchec(3, A_10H.minus(Duration.ofMinutes(3)), A_10H, CauseEchecOcr.DELAI_DEPASSE));
    }

    @Test
    void une_issue_ignoree_par_la_base_n_est_pas_annoncee_comme_transition() {
        Dossier dossier = pret();
        fournisseur = document -> {
            // pendant la lecture, un autre traitement abandonne l'essai et le relance
            Dossier enCours = enBase(dossier);
            Instant plusTard = A_10H.plus(Duration.ofMinutes(3));
            dossiers.enregistrerIssueDeLecture(enCours.abandonner(plusTard, REGLES), Optional.empty());
            dossiers.reserverPourLecture(plusTard.plusSeconds(10), 1);
            return REUSSIE;
        };

        List<EvenementDeLecture> transitions = traitement(5).traiterUnCycle();

        assertThat(enBase(dossier).ocr()).isEqualTo(new SuiviOcr.EnCours(2, A_10H.plus(Duration.ofMinutes(3)).plusSeconds(10)));
        assertThat(transitions).containsExactly(
                new TransitionOcr(dossier.numero(), StatutDossier.OCR_EN_COURS, 1, Optional.empty()));
    }

    @Test
    void le_lot_compte_au_moins_un_dossier() {
        assertThatThrownBy(() -> traitement(0)).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("lot");
    }
}

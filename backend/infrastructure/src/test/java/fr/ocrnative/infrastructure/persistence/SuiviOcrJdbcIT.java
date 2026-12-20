package fr.ocrnative.infrastructure.persistence;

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
import fr.ocrnative.domain.ocr.LectureOcr;
import fr.ocrnative.domain.ocr.ValeurLue;
import fr.ocrnative.infrastructure.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Persistance du suivi de lecture (US-8.3, #82). La base est partagée par tous les tests d'intégration :
 * chaque test commence par mettre de côté les dossiers en attente ou en cours laissés par les autres,
 * pour qu'aucune réservation ne les prenne.
 */
@IntegrationTest
class SuiviOcrJdbcIT {

    private static final ReglesDeLecture REGLES = new ReglesDeLecture(3, Duration.ofSeconds(10), Duration.ofMinutes(2));
    private static final Instant A_10H = Instant.parse("2001-03-01T09:00:00Z");
    private static final ChampsLus LIEU_ILLISIBLE = new ChampsLus(ValeurLue.lue("LE GALL"), ValeurLue.lue("MARIE, LOUISE"),
            ValeurLue.lue("14 07 1990"), ValeurLue.illisible(), ValeurLue.lue("AB12CD345"), ValeurLue.absente());

    @Autowired
    private DossiersJdbc dossiers;

    @Autowired
    private JdbcClient jdbc;

    @BeforeEach
    void mettreDeCoteLesDossiersDesAutresTests() {
        jdbc.sql("UPDATE dossier SET prochaine_tentative_ocr = '9999-12-31T00:00:00Z' WHERE statut = 'SOUMIS'").update();
        jdbc.sql("UPDATE dossier SET debut_ocr = '9999-12-31T00:00:00Z' WHERE statut = 'OCR_EN_COURS'").update();
    }

    private static IdentiteDeclaree identite() {
        SaisieIdentite saisie = new SaisieIdentite("Le Gall", null, "Marie, Louise", new SaisieDate("14", "07", "1990"),
                "Paris 15e (75)", "ab12 cd345", new SaisieDate("03", "05", "2036"));
        return ((ResultatValidation.Valide) IdentiteDeclaree.valider(saisie, () -> Instant.parse("2026-12-20T12:00:00Z")))
                .identite();
    }

    /** Dossier déposé, donc prêt, à l'instant {@code depot}. */
    private Dossier deposeA(Instant depot) {
        IdentifiantDossier id = IdentifiantDossier.nouveau();
        PieceJointe piece = new PieceJointe(TypeDocument.PNG, 19_000, 1, new Empreinte("d".repeat(64)),
                new ReferenceStockage(id.valeur().toString()));
        Dossier dossier = Dossier.soumettre(id, dossiers.prochainNumero(2001), depot, identite(), piece);
        dossiers.enregistrer(dossier);
        return dossier;
    }

    private Dossier relu(Dossier dossier) {
        return dossiers.parNumero(dossier.numero()).orElseThrow();
    }

    @Test
    void un_dossier_depose_est_relu_SOUMIS_sans_essai_et_pret_a_l_instant_du_depot() {
        Dossier depose = deposeA(A_10H);

        assertThat(relu(depose)).isEqualTo(depose);
        assertThat(relu(depose).ocr()).isEqualTo(new SuiviOcr.EnAttente(0, A_10H));
    }

    @Test
    void la_reservation_prend_un_lot_des_dossiers_prets_les_plus_anciens_d_abord() {
        List<Dossier> prets = new ArrayList<>();
        for (int i = 7; i >= 1; i--) {
            prets.add(deposeA(A_10H.minusSeconds(i)));
        }
        Dossier pasEncorePret = deposeA(A_10H.plusSeconds(5));

        List<Dossier> reserves = dossiers.reserverPourLecture(A_10H, 5);

        assertThat(reserves).extracting(Dossier::numero)
                .containsExactlyElementsOf(prets.subList(0, 5).stream().map(Dossier::numero).toList());
        assertThat(reserves).allSatisfy(reserve -> {
            assertThat(reserve.ocr()).isEqualTo(new SuiviOcr.EnCours(1, A_10H));
            assertThat(relu(reserve)).isEqualTo(reserve);
        });
        // la règle de commencerLecture est écrite en SQL : les deux doivent donner le même dossier
        assertThat(reserves).containsExactlyElementsOf(prets.subList(0, 5).stream()
                .map(pret -> pret.commencerLecture(A_10H)).toList());
        assertThat(relu(prets.get(5)).statut()).isEqualTo(StatutDossier.SOUMIS);
        assertThat(relu(pasEncorePret).statut()).isEqualTo(StatutDossier.SOUMIS);
        assertThat(dossiers.reserverPourLecture(A_10H, 5)).extracting(Dossier::numero)
                .containsExactly(prets.get(5).numero(), prets.get(6).numero());
        assertThat(dossiers.reserverPourLecture(A_10H, 5)).isEmpty();
    }

    @Test
    void une_lecture_reussie_est_relue_telle_qu_enregistree_avec_l_etat_des_6_valeurs() {
        deposeA(A_10H);
        Dossier enCours = dossiers.reserverPourLecture(A_10H, 1).getFirst();
        Dossier lu = enCours.enregistrerLecture(new LectureOcr.Reussie(LIEU_ILLISIBLE), A_10H.plusSeconds(2), REGLES);

        assertThat(dossiers.enregistrerIssueDeLecture(lu, lu.comparer())).isTrue();

        assertThat(relu(lu)).isEqualTo(lu);
        assertThat(relu(lu).ocr()).isEqualTo(new SuiviOcr.Terminee(1, A_10H, A_10H.plusSeconds(2), LIEU_ILLISIBLE));
    }

    @Test
    void un_dossier_OCR_TERMINE_sans_valeurs_lues_est_signale_clairement() {
        deposeA(A_10H);
        Dossier lu = dossiers.reserverPourLecture(A_10H, 1).getFirst()
                .enregistrerLecture(new LectureOcr.Reussie(LIEU_ILLISIBLE), A_10H.plusSeconds(2), REGLES);
        dossiers.enregistrerIssueDeLecture(lu, lu.comparer());
        jdbc.sql("DELETE FROM lecture_ocr WHERE dossier_id = :id").param("id", lu.id().valeur()).update();

        assertThatThrownBy(() -> relu(lu))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Dossier " + lu.numero().valeur() + " OCR_TERMINE sans valeurs lues (table lecture_ocr)");
    }

    @Test
    void un_lot_compte_au_moins_un_dossier() {
        assertThatThrownBy(() -> dossiers.reserverPourLecture(A_10H, 0))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("lot");
    }

    @Test
    void un_echec_relance_puis_un_echec_definitif_sont_relus_tels_qu_enregistres() {
        deposeA(A_10H);
        Dossier essai1 = dossiers.reserverPourLecture(A_10H, 1).getFirst();
        Dossier relance = essai1.enregistrerLecture(
                new LectureOcr.Echouee(CauseEchecOcr.FOURNISSEUR_INDISPONIBLE), A_10H.plusSeconds(1), REGLES);
        assertThat(dossiers.enregistrerIssueDeLecture(relance, relance.comparer())).isTrue();
        assertThat(relu(relance)).isEqualTo(relance);
        assertThat(relu(relance).ocr()).isEqualTo(new SuiviOcr.EnAttente(1, A_10H.plusSeconds(11)));

        assertThat(dossiers.reserverPourLecture(A_10H.plusSeconds(10), 1)).isEmpty();
        Dossier essai2 = dossiers.reserverPourLecture(A_10H.plusSeconds(11), 1).getFirst();
        Dossier echoue = essai2.enregistrerLecture(
                new LectureOcr.Echouee(CauseEchecOcr.PIECE_INTROUVABLE), A_10H.plusSeconds(12), REGLES);
        assertThat(dossiers.enregistrerIssueDeLecture(echoue, echoue.comparer())).isTrue();

        assertThat(relu(echoue).ocr()).isEqualTo(new SuiviOcr.EnEchec(2, A_10H.plusSeconds(11), A_10H.plusSeconds(12),
                CauseEchecOcr.PIECE_INTROUVABLE));
    }

    @Test
    void la_reponse_tardive_d_un_essai_abandonne_puis_relance_n_ecrase_rien() {
        deposeA(A_10H);
        Dossier essai1 = dossiers.reserverPourLecture(A_10H, 1).getFirst();
        Instant troisMinutesPlusTard = A_10H.plus(Duration.ofMinutes(3));
        assertThat(dossiers.lecturesCommenceesAvant(troisMinutesPlusTard.minus(REGLES.delaiAbandon())))
                .extracting(Dossier::numero).containsExactly(essai1.numero());
        assertThat(dossiers.enregistrerIssueDeLecture(essai1.abandonner(troisMinutesPlusTard, REGLES), Optional.empty())).isTrue();
        Dossier lectureTardiveSurDossierSoumis = essai1.enregistrerLecture(
                new LectureOcr.Reussie(LIEU_ILLISIBLE), troisMinutesPlusTard.plusSeconds(1), REGLES);

        assertThat(dossiers.enregistrerIssueDeLecture(lectureTardiveSurDossierSoumis, lectureTardiveSurDossierSoumis.comparer())).isFalse();
        assertThat(relu(essai1).statut()).isEqualTo(StatutDossier.SOUMIS);

        Dossier essai2 = dossiers.reserverPourLecture(troisMinutesPlusTard.plusSeconds(10), 1).getFirst();
        assertThat(dossiers.enregistrerIssueDeLecture(lectureTardiveSurDossierSoumis, lectureTardiveSurDossierSoumis.comparer())).isFalse();

        assertThat(relu(essai1)).isEqualTo(essai2);
        assertThat(relu(essai1).ocr()).isEqualTo(new SuiviOcr.EnCours(2, troisMinutesPlusTard.plusSeconds(10)));
    }

    @Test
    void seules_les_lectures_commencees_strictement_avant_la_limite_sont_a_abandonner() {
        deposeA(A_10H);
        deposeA(A_10H);
        Dossier ancienne = dossiers.reserverPourLecture(A_10H, 1).getFirst();
        Dossier recente = dossiers.reserverPourLecture(A_10H.plusSeconds(60), 1).getFirst();

        assertThat(dossiers.lecturesCommenceesAvant(A_10H.plusSeconds(60))).containsExactly(ancienne);
        assertThat(dossiers.lecturesCommenceesAvant(A_10H.plusSeconds(61))).containsExactly(ancienne, recente);
        assertThat(dossiers.lecturesCommenceesAvant(A_10H)).isEmpty();
    }

    @Test
    void quatre_traitements_en_parallele_reservent_chacun_des_20_dossiers_une_seule_fois() throws Exception {
        List<NumeroDossier> deposes = IntStream.range(0, 20).mapToObj(i -> deposeA(A_10H.minusSeconds(i)).numero()).toList();
        CountDownLatch depart = new CountDownLatch(1);
        Callable<List<NumeroDossier>> traitement = () -> {
            depart.await();
            return dossiers.reserverPourLecture(A_10H, 5).stream().map(Dossier::numero).toList();
        };

        List<NumeroDossier> reserves = new ArrayList<>();
        try (ExecutorService executeur = Executors.newFixedThreadPool(4)) {
            List<Future<List<NumeroDossier>>> lots = IntStream.range(0, 4).mapToObj(i -> executeur.submit(traitement)).toList();
            depart.countDown();
            for (Future<List<NumeroDossier>> lot : lots) {
                reserves.addAll(lot.get());
            }
        }

        assertThat(reserves).doesNotHaveDuplicates().containsExactlyInAnyOrderElementsOf(deposes);
    }
}

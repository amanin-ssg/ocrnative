package fr.ocrnative.infrastructure.persistence;

import fr.ocrnative.application.port.in.DetailDossier;
import fr.ocrnative.application.port.in.DetailDossier.ChampSaisi;
import fr.ocrnative.application.port.out.PieceStockee;
import fr.ocrnative.domain.comparaison.ComparaisonChamp;
import fr.ocrnative.domain.comparaison.MotifEcart;
import fr.ocrnative.domain.comparaison.Verdict;
import fr.ocrnative.domain.dossier.Dossier;
import fr.ocrnative.domain.dossier.Empreinte;
import fr.ocrnative.domain.dossier.IdentifiantDossier;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.PieceJointe;
import fr.ocrnative.domain.dossier.ReferenceStockage;
import fr.ocrnative.domain.dossier.ReglesDeLecture;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.identite.IdentiteDeclaree;
import fr.ocrnative.domain.identite.ResultatValidation;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.identite.SaisieIdentite;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.ChampsLus;
import fr.ocrnative.domain.ocr.LectureOcr;
import fr.ocrnative.domain.ocr.ValeurLue;
import fr.ocrnative.domain.saisie.Champ;
import fr.ocrnative.infrastructure.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Lecture du détail d'un dossier pour la vue agent (US-11.1, #114) : saisie, comparaison figée, statuts.
 * La base est partagée par tous les tests d'intégration : ce test crée ses dossiers dans les années 2021 à 2024.
 * <p>
 * Le {@code @BeforeEach} repousse à l'an 9999 les dossiers SOUMIS et OCR_EN_COURS des autres tests, pour que
 * {@code reserverPourLecture} prenne celui du test ; cela suppose que les tests d'intégration tournent en série.
 */
@IntegrationTest
class DetailsDossiersJdbcIT {

    private static final ReglesDeLecture REGLES = new ReglesDeLecture(3, Duration.ofSeconds(10), Duration.ofMinutes(2));
    private static final ChampsLus TROIS_ECARTS = new ChampsLus(ValeurLue.lue("DUPONT"), ValeurLue.lue("MARIE"),
            ValeurLue.lue("14 07 1990"), ValeurLue.illisible(), ValeurLue.lue("AB12CD845"), ValeurLue.lue("03 05 2033"));
    private static final List<ChampSaisi> SAISIES_MARIE = List.of(
            new ChampSaisi(Champ.NOM_DE_NAISSANCE, "Dupont"),
            new ChampSaisi(Champ.PRENOMS, "Marie, Louise"),
            new ChampSaisi(Champ.DATE_DE_NAISSANCE, "14/07/1990"),
            new ChampSaisi(Champ.LIEU_DE_NAISSANCE, "Lyon (69)"),
            new ChampSaisi(Champ.NUMERO_DOCUMENT, "AB12CD345"),
            new ChampSaisi(Champ.DATE_EXPIRATION, "03/05/2033"));

    @Autowired
    private DetailsDossiersJdbc details;

    @Autowired
    private DossiersJdbc dossiers;

    @Autowired
    private JdbcClient jdbc;

    @BeforeEach
    void mettreDeCoteLesDossiersDesAutresTests() {
        jdbc.sql("UPDATE dossier SET prochaine_tentative_ocr = '9999-12-31T00:00:00Z' WHERE statut = 'SOUMIS'").update();
        jdbc.sql("UPDATE dossier SET debut_ocr = '9999-12-31T00:00:00Z' WHERE statut = 'OCR_EN_COURS'").update();
    }

    /** Saisie de la démo, avec des espaces en trop que la normalisation retire. */
    private static IdentiteDeclaree identite(String nomDUsage) {
        SaisieIdentite saisie = new SaisieIdentite("  Dupont ", nomDUsage, "Marie,  Louise", new SaisieDate("14", "7", "1990"),
                "Lyon (69)", "ab12cd345", new SaisieDate("3", "05", "2033"));
        return ((ResultatValidation.Valide) IdentiteDeclaree.valider(saisie, () -> Instant.parse("2026-12-20T12:00:00Z")))
                .identite();
    }

    /** Dossier SOUMIS déposé le 19 décembre de {@code annee}, prêt aussitôt. */
    private Dossier depose(int annee, TypeDocument type, String nomDUsage) {
        IdentifiantDossier id = IdentifiantDossier.nouveau();
        PieceJointe piece = new PieceJointe(type, 19_000, 1, new Empreinte("e".repeat(64)),
                new ReferenceStockage(id.valeur().toString()));
        Dossier dossier = Dossier.soumettre(id, dossiers.prochainNumero(annee), Instant.parse(annee + "-12-19T09:00:00Z"),
                identite(nomDUsage), piece);
        dossiers.enregistrer(dossier);
        return dossier;
    }

    private Dossier enCours(int annee, String nomDUsage) {
        Dossier depose = depose(annee, TypeDocument.PNG, nomDUsage);
        Dossier enCours = dossiers.reserverPourLecture(Instant.parse(annee + "-12-19T09:00:00Z"), 1).getFirst();
        assertThat(enCours.numero()).isEqualTo(depose.numero());
        return enCours;
    }

    /** Dossier lu, dont l'issue est enregistrée avec sa comparaison. */
    private Dossier lu(int annee, LectureOcr lecture) {
        return lu(annee, lecture, null);
    }

    private Dossier lu(int annee, LectureOcr lecture, String nomDUsage) {
        Dossier enCours = enCours(annee, nomDUsage);
        Dossier issue = enCours.enregistrerLecture(lecture, Instant.parse(annee + "-12-19T09:00:02Z"), REGLES);
        dossiers.enregistrerIssueDeLecture(issue, issue.comparer());
        return issue;
    }

    @Test
    void un_dossier_lu_avec_ecarts_donne_sa_saisie_et_sa_comparaison_dans_l_ordre_du_formulaire() {
        Dossier depose = lu(2021, new LectureOcr.Reussie(TROIS_ECARTS), "Martin");

        DetailDossier detail = details.detail(depose.numero()).orElseThrow();

        assertThat(detail.numero()).isEqualTo(depose.numero());
        assertThat(detail.deposeLe()).isEqualTo(LocalDate.of(2021, 12, 19));
        assertThat(detail.statut()).isEqualTo(StatutDossier.OCR_TERMINE);
        assertThat(detail.causeEchec()).isEmpty();
        assertThat(detail.typePiece()).isEqualTo(TypeDocument.PNG);
        assertThat(detail.nomDUsage()).contains("Martin");
        assertThat(detail.saisies()).isEqualTo(SAISIES_MARIE);
        assertThat(detail.champsEnErreur()).contains(3);
        assertThat(detail.comparaison().orElseThrow().champs())
                .extracting(ComparaisonChamp::champ, ComparaisonChamp::saisie, ComparaisonChamp::lue,
                        ComparaisonChamp::verdict, ComparaisonChamp::motif)
                .containsExactly(
                        tuple(Champ.NOM_DE_NAISSANCE, "Dupont", Optional.of("DUPONT"), Verdict.CONFORME, Optional.empty()),
                        tuple(Champ.PRENOMS, "Marie, Louise", Optional.of("MARIE"), Verdict.EN_ERREUR,
                                Optional.of(MotifEcart.VALEURS_DIFFERENTES)),
                        tuple(Champ.DATE_DE_NAISSANCE, "14/07/1990", Optional.of("14 07 1990"), Verdict.CONFORME,
                                Optional.empty()),
                        tuple(Champ.LIEU_DE_NAISSANCE, "Lyon (69)", Optional.empty(), Verdict.EN_ERREUR,
                                Optional.of(MotifEcart.NON_LU_ILLISIBLE)),
                        tuple(Champ.NUMERO_DOCUMENT, "AB12CD345", Optional.of("AB12CD845"), Verdict.EN_ERREUR,
                                Optional.of(MotifEcart.VALEURS_DIFFERENTES)),
                        tuple(Champ.DATE_EXPIRATION, "03/05/2033", Optional.of("03 05 2033"), Verdict.CONFORME,
                                Optional.empty()));
    }

    @Test
    void la_comparaison_est_lue_telle_qu_elle_a_ete_enregistree_sans_recalcul() {
        Dossier lu = lu(2022, new LectureOcr.Reussie(TROIS_ECARTS));
        // comme si les règles avaient changé depuis : la ligne enregistrée diffère de ce que donnerait un recalcul
        jdbc.sql("""
                        UPDATE comparaison_champ SET verdict = 'CONFORME', motif = NULL, valeur_saisie = 'MARIE'
                        WHERE dossier_id = :id AND champ = 'prenoms'""")
                .param("id", lu.id().valeur()).update();

        DetailDossier detail = details.detail(lu.numero()).orElseThrow();

        assertThat(detail.champsEnErreur()).contains(2);
        assertThat(detail.comparaison().orElseThrow().champ(Champ.PRENOMS))
                .isEqualTo(new ComparaisonChamp(Champ.PRENOMS, "MARIE", Optional.of("MARIE"), Optional.empty()));
        assertThat(detail.saisies()).isEqualTo(SAISIES_MARIE);
    }

    @Test
    void un_dossier_en_echec_donne_sa_cause_ses_6_saisies_et_aucune_comparaison() {
        Dossier echec = lu(2023, new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU));

        DetailDossier detail = details.detail(echec.numero()).orElseThrow();

        assertThat(detail.statut()).isEqualTo(StatutDossier.OCR_ECHEC);
        assertThat(detail.causeEchec()).contains(CauseEchecOcr.DOCUMENT_NON_RECONNU);
        assertThat(detail.saisies()).isEqualTo(SAISIES_MARIE);
        assertThat(detail.comparaison()).isEmpty();
        assertThat(detail.champsEnErreur()).isEmpty();
        assertThat(detail.nomDUsage()).isEmpty();
    }

    @Test
    void sans_comparaison_un_dossier_soumis_en_cours_ou_lu_avant_rattrapage_n_a_que_sa_saisie() {
        Dossier luSansComparaison = lu(2024, new LectureOcr.Reussie(TROIS_ECARTS));
        jdbc.sql("DELETE FROM comparaison_champ WHERE dossier_id = :id").param("id", luSansComparaison.id().valeur())
                .update();
        Dossier enCours = enCours(2024, null);
        Dossier soumis = depose(2024, TypeDocument.PDF, null);

        assertThat(List.of(soumis, enCours, luSansComparaison))
                .extracting(dossier -> details.detail(dossier.numero()).orElseThrow())
                .allSatisfy(detail -> {
                    assertThat(detail.saisies()).isEqualTo(SAISIES_MARIE);
                    assertThat(detail.comparaison()).isEmpty();
                    assertThat(detail.causeEchec()).isEmpty();
                })
                .extracting(DetailDossier::statut, DetailDossier::typePiece)
                .containsExactly(tuple(StatutDossier.SOUMIS, TypeDocument.PDF),
                        tuple(StatutDossier.OCR_EN_COURS, TypeDocument.PNG),
                        tuple(StatutDossier.OCR_TERMINE, TypeDocument.PNG));
    }

    @Test
    void un_numero_inconnu_donne_un_dossier_inconnu() {
        assertThat(details.detail(new NumeroDossier(2024, 999_999))).isEmpty();
    }

    @Test
    void la_piece_d_un_dossier_donne_son_type_et_sa_reference_de_stockage() {
        Dossier soumis = depose(2024, TypeDocument.PDF, null);

        assertThat(details.piece(soumis.numero()))
                .contains(new PieceStockee(TypeDocument.PDF, soumis.piece().reference()));
        assertThat(details.piece(new NumeroDossier(2024, 999_998))).isEmpty();
    }
}

package fr.ocrnative.infrastructure.persistence;

import fr.ocrnative.application.port.in.DetailDossier;
import fr.ocrnative.application.port.in.ResumeDossier;
import fr.ocrnative.domain.decision.DossierADecider;
import fr.ocrnative.domain.decision.OrigineValeur;
import fr.ocrnative.domain.decision.ResultatDecision;
import fr.ocrnative.domain.decision.ValeurRetenue;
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
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Enregistrement de la validation par l'agent (US-12.2, #134) : V5, aller-retour, conservation de la trace,
 * atomicité, concurrence, et lecture du détail et de la liste d'un dossier validé.
 * La base est partagée par tous les tests d'intégration : ce test crée ses dossiers dans les années 2003 à 2008.
 * <p>
 * Le {@code @BeforeEach} repousse à l'an 9999 les dossiers SOUMIS et OCR_EN_COURS des autres tests, pour que
 * {@code reserverPourLecture} prenne celui du test ; cela suppose que les tests d'intégration tournent en série.
 */
@IntegrationTest
class ValidationsDossiersJdbcIT {

    private static final ReglesDeLecture REGLES = new ReglesDeLecture(3, Duration.ofSeconds(10), Duration.ofMinutes(2));
    private static final ChampsLus TROIS_ECARTS = new ChampsLus(ValeurLue.lue("DUPONT"), ValeurLue.lue("MARIE"),
            ValeurLue.lue("14 07 1990"), ValeurLue.illisible(), ValeurLue.lue("AB12CD845"), ValeurLue.lue("03 05 2033"));
    private static final Instant VALIDE_LE = Instant.parse("2026-12-22T13:05:00Z");
    /** Écarts tranchés : prénoms saisis, lieu corrigé, numéro lu. */
    private static final List<ValeurRetenue> ECARTS_TRANCHES = List.of(
            new ValeurRetenue(Champ.NOM_DE_NAISSANCE, OrigineValeur.SAISIE, "Dupont", Optional.empty()),
            new ValeurRetenue(Champ.PRENOMS, OrigineValeur.SAISIE, "Marie, Louise", Optional.empty()),
            new ValeurRetenue(Champ.DATE_DE_NAISSANCE, OrigineValeur.SAISIE, "14/07/1990", Optional.empty()),
            new ValeurRetenue(Champ.LIEU_DE_NAISSANCE, OrigineValeur.CORRECTION, "Lyon 3e (69)",
                    Optional.of("  Lyon   3e (69) ")),
            new ValeurRetenue(Champ.NUMERO_DOCUMENT, OrigineValeur.LECTURE, "AB12CD845", Optional.empty()),
            new ValeurRetenue(Champ.DATE_EXPIRATION, OrigineValeur.SAISIE, "03/05/2033", Optional.empty()));

    @Autowired
    private ValidationsDossiersJdbc validations;

    @Autowired
    private DetailsDossiersJdbc details;

    @Autowired
    private ResumesDossiersJdbc resumes;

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
        SaisieIdentite saisie = new SaisieIdentite("  Dupont ", null, "Marie,  Louise", new SaisieDate("14", "7", "1990"),
                "Lyon (69)", "ab12cd345", new SaisieDate("3", "05", "2033"));
        return ((ResultatValidation.Valide) IdentiteDeclaree.valider(saisie, () -> Instant.parse("2026-12-20T12:00:00Z")))
                .identite();
    }

    /** Dossier déposé le 19 décembre de {@code annee}, lu, dont l'issue est enregistrée avec sa comparaison. */
    private Dossier lu(int annee, LectureOcr lecture) {
        IdentifiantDossier id = IdentifiantDossier.nouveau();
        PieceJointe piece = new PieceJointe(TypeDocument.PNG, 19_000, 1, new Empreinte("e".repeat(64)),
                new ReferenceStockage(id.valeur().toString()));
        Dossier depose = Dossier.soumettre(id, dossiers.prochainNumero(annee),
                Instant.parse(annee + "-12-19T09:00:00Z"), identite(), piece);
        dossiers.enregistrer(depose);
        Dossier enCours = dossiers.reserverPourLecture(Instant.parse(annee + "-12-19T09:00:00Z"), 1).getFirst();
        assertThat(enCours.numero()).isEqualTo(depose.numero());
        Dossier issue = enCours.enregistrerLecture(lecture, Instant.parse(annee + "-12-19T09:00:02Z"), REGLES);
        dossiers.enregistrerIssueDeLecture(issue, issue.comparer());
        return issue;
    }

    private static ResultatDecision.Acceptee acceptee(NumeroDossier numero, List<ValeurRetenue> valeurs) {
        return new ResultatDecision.Acceptee(numero, VALIDE_LE, valeurs);
    }

    /** La trace du dossier : saisie (ligne du dossier hors statut et validation), lecture et comparaison. */
    private List<Object> trace(UUID id) {
        return List.of(
                jdbc.sql("SELECT * FROM dossier WHERE id = :id").param("id", id).query().singleRow().entrySet().stream()
                        .filter(colonne -> !List.of("statut", "valide_le").contains(colonne.getKey())).toList(),
                jdbc.sql("SELECT * FROM lecture_ocr WHERE dossier_id = :id").param("id", id).query().listOfRows(),
                jdbc.sql("SELECT * FROM comparaison_champ WHERE dossier_id = :id ORDER BY ordre").param("id", id)
                        .query().listOfRows());
    }

    private String statut(UUID id) {
        return jdbc.sql("SELECT statut FROM dossier WHERE id = :id").param("id", id).query(String.class).single();
    }

    private int valeursRetenues(UUID id) {
        return jdbc.sql("SELECT count(*) FROM valeur_retenue WHERE dossier_id = :id").param("id", id)
                .query(Integer.class).single();
    }

    @Test
    void un_dossier_lu_se_lit_a_decider_avec_sa_date_de_depot_ses_saisies_et_sa_comparaison() {
        Dossier lu = lu(2003, new LectureOcr.Reussie(TROIS_ECARTS));

        DossierADecider aDecider = validations.aDecider(lu.numero()).orElseThrow();

        assertThat(aDecider.numero()).isEqualTo(lu.numero());
        assertThat(aDecider.statut()).isEqualTo(StatutDossier.OCR_TERMINE);
        assertThat(aDecider.soumisLe()).isEqualTo(LocalDate.of(2003, 12, 19));
        assertThat(aDecider.saisies()).containsEntry(Champ.PRENOMS, "Marie, Louise")
                .containsEntry(Champ.DATE_EXPIRATION, "03/05/2033").hasSize(6);
        assertThat(aDecider.comparaison().orElseThrow().nombreDErreurs()).isEqualTo(3);
        assertThat(validations.aDecider(new NumeroDossier(2003, 999_999))).isEmpty();
    }

    @Test
    void la_validation_ecrit_le_statut_l_instant_et_6_valeurs_retenues_sans_toucher_a_la_trace() {
        Dossier lu = lu(2004, new LectureOcr.Reussie(TROIS_ECARTS));
        List<Object> avant = trace(lu.id().valeur());

        boolean ecrit = validations.enregistrer(validations.aDecider(lu.numero()).orElseThrow(),
                acceptee(lu.numero(), ECARTS_TRANCHES));

        assertThat(ecrit).isTrue();
        assertThat(statut(lu.id().valeur())).isEqualTo("VALIDE");
        assertThat(jdbc.sql("SELECT valide_le FROM dossier WHERE id = :id").param("id", lu.id().valeur())
                .query(java.time.OffsetDateTime.class).single().toInstant()).isEqualTo(VALIDE_LE);
        assertThat(jdbc.sql("""
                        SELECT champ, ordre, origine, valeur, correction_brute FROM valeur_retenue
                        WHERE dossier_id = :id ORDER BY ordre""").param("id", lu.id().valeur()).query().listOfRows())
                .extracting(ligne -> ligne.get("champ"), ligne -> ligne.get("origine"), ligne -> ligne.get("valeur"),
                        ligne -> ligne.get("correction_brute"))
                .containsExactly(
                        tuple("nomDeNaissance", "SAISIE", "Dupont", null),
                        tuple("prenoms", "SAISIE", "Marie, Louise", null),
                        tuple("dateDeNaissance", "SAISIE", "14/07/1990", null),
                        tuple("lieuDeNaissance", "CORRECTION", "Lyon 3e (69)", "  Lyon   3e (69) "),
                        tuple("numeroDocument", "LECTURE", "AB12CD845", null),
                        tuple("dateExpiration", "SAISIE", "03/05/2033", null));
        assertThat(trace(lu.id().valeur())).isEqualTo(avant);
    }

    @Test
    void un_dossier_valide_apres_lecture_se_lit_avec_sa_comparaison_ses_valeurs_retenues_et_dans_la_liste() {
        Dossier lu = lu(2005, new LectureOcr.Reussie(TROIS_ECARTS));
        validations.enregistrer(validations.aDecider(lu.numero()).orElseThrow(), acceptee(lu.numero(), ECARTS_TRANCHES));

        DetailDossier detail = details.detail(lu.numero()).orElseThrow();
        assertThat(detail.statut()).isEqualTo(StatutDossier.VALIDE);
        assertThat(detail.causeEchec()).isEmpty();
        assertThat(detail.champsEnErreur()).contains(3);
        assertThat(detail.validation()).contains(new DetailDossier.Validation(VALIDE_LE, ECARTS_TRANCHES));

        assertThat(resumes.lister(Optional.of(StatutDossier.VALIDE)))
                .filteredOn(resume -> resume.numero().equals(lu.numero()))
                .containsExactly(new ResumeDossier(lu.numero(), LocalDate.of(2005, 12, 19), StatutDossier.VALIDE,
                        Optional.of(3), Optional.empty()));
        assertThat(resumes.lister(Optional.of(StatutDossier.VALIDE))).extracting(ResumeDossier::statut)
                .containsOnly(StatutDossier.VALIDE);
        DossierADecider relu = validations.aDecider(lu.numero()).orElseThrow();
        assertThat(relu.statut()).isEqualTo(StatutDossier.VALIDE);
        assertThat(relu.comparaison()).isPresent();
    }

    @Test
    void un_dossier_valide_apres_echec_garde_sa_cause_dans_le_detail_et_la_liste() {
        Dossier echec = lu(2006, new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU));
        DossierADecider aDecider = validations.aDecider(echec.numero()).orElseThrow();
        assertThat(aDecider.statut()).isEqualTo(StatutDossier.OCR_ECHEC);
        assertThat(aDecider.comparaison()).isEmpty();
        List<ValeurRetenue> saisies = ECARTS_TRANCHES.stream().map(valeur -> new ValeurRetenue(valeur.champ(),
                OrigineValeur.SAISIE, aDecider.saisies().get(valeur.champ()), Optional.empty())).toList();

        assertThat(validations.enregistrer(aDecider, acceptee(echec.numero(), saisies))).isTrue();

        DetailDossier detail = details.detail(echec.numero()).orElseThrow();
        assertThat(detail.statut()).isEqualTo(StatutDossier.VALIDE);
        assertThat(detail.causeEchec()).contains(CauseEchecOcr.DOCUMENT_NON_RECONNU);
        assertThat(detail.comparaison()).isEmpty();
        assertThat(detail.validation().orElseThrow().valeurs()).isEqualTo(saisies);
        assertThat(resumes.lister(Optional.empty())).filteredOn(resume -> resume.numero().equals(echec.numero()))
                .containsExactly(new ResumeDossier(echec.numero(), LocalDate.of(2006, 12, 19), StatutDossier.VALIDE,
                        Optional.empty(), Optional.of(CauseEchecOcr.DOCUMENT_NON_RECONNU)));
    }

    @Test
    void deux_validations_simultanees_une_seule_reussit_sans_valeur_en_double() throws Exception {
        Dossier lu = lu(2007, new LectureOcr.Reussie(TROIS_ECARTS));
        DossierADecider aDecider = validations.aDecider(lu.numero()).orElseThrow();
        CountDownLatch depart = new CountDownLatch(1);
        Callable<Boolean> valider = () -> {
            depart.await();
            return validations.enregistrer(aDecider, acceptee(lu.numero(), ECARTS_TRANCHES));
        };

        List<Boolean> issues;
        try (ExecutorService deuxOnglets = Executors.newFixedThreadPool(2)) {
            List<Future<Boolean>> futures = List.of(deuxOnglets.submit(valider), deuxOnglets.submit(valider));
            depart.countDown();
            issues = List.of(futures.get(0).get(), futures.get(1).get());
        }

        assertThat(issues).containsExactlyInAnyOrder(true, false);
        assertThat(valeursRetenues(lu.id().valeur())).isEqualTo(6);
        // relu après coup : le dossier est validé, une nouvelle écriture sur l'état lu avant échoue aussi
        assertThat(validations.enregistrer(aDecider, acceptee(lu.numero(), ECARTS_TRANCHES))).isFalse();
    }

    @Test
    void si_l_ecriture_des_valeurs_retenues_echoue_le_dossier_garde_son_statut() {
        Dossier lu = lu(2008, new LectureOcr.Reussie(TROIS_ECARTS));
        DossierADecider aDecider = validations.aDecider(lu.numero()).orElseThrow();
        // une ligne déjà là (clé dossier + champ) fait échouer l'insertion des valeurs retenues
        jdbc.sql("""
                        INSERT INTO valeur_retenue (dossier_id, champ, ordre, origine, valeur)
                        VALUES (:id, 'dateExpiration', 6, 'SAISIE', '03/05/2033')""")
                .param("id", lu.id().valeur()).update();

        assertThatThrownBy(() -> validations.enregistrer(aDecider, acceptee(lu.numero(), ECARTS_TRANCHES)))
                .isInstanceOf(RuntimeException.class);

        assertThat(statut(lu.id().valeur())).isEqualTo("OCR_TERMINE");
        assertThat(jdbc.sql("SELECT valide_le FROM dossier WHERE id = :id").param("id", lu.id().valeur())
                .query().singleRow().get("valide_le")).isNull();
        assertThat(valeursRetenues(lu.id().valeur())).isEqualTo(1);
        jdbc.sql("DELETE FROM valeur_retenue WHERE dossier_id = :id").param("id", lu.id().valeur()).update();
    }

    @Test
    void la_base_refuse_un_dossier_valide_sans_instant_de_validation() {
        Dossier lu = lu(2008, new LectureOcr.Reussie(TROIS_ECARTS));

        assertThatThrownBy(() -> jdbc.sql("UPDATE dossier SET statut = 'VALIDE' WHERE id = :id")
                .param("id", lu.id().valeur()).update()).isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> jdbc.sql("UPDATE dossier SET valide_le = now() WHERE id = :id")
                .param("id", lu.id().valeur()).update()).isInstanceOf(RuntimeException.class);
    }
}

package fr.ocrnative.infrastructure.web;

import com.jayway.jsonpath.JsonPath;
import fr.ocrnative.domain.dossier.Dossier;
import fr.ocrnative.domain.dossier.Empreinte;
import fr.ocrnative.domain.dossier.IdentifiantDossier;
import fr.ocrnative.domain.dossier.PieceJointe;
import fr.ocrnative.domain.dossier.ReferenceStockage;
import fr.ocrnative.domain.dossier.ReglesDeLecture;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.identite.IdentiteDeclaree;
import fr.ocrnative.domain.identite.ResultatValidation;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.identite.SaisieIdentite;
import fr.ocrnative.domain.ocr.ChampsLus;
import fr.ocrnative.domain.ocr.LectureOcr;
import fr.ocrnative.domain.ocr.ValeurLue;
import fr.ocrnative.infrastructure.IntegrationTest;
import fr.ocrnative.infrastructure.persistence.DossiersJdbc;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Validation agent de bout en bout côté backend (US-12.3, #135) : HTTP, cas d'usage, PostgreSQL, journaux. La base est
 * partagée : ce test crée ses dossiers dans l'année 2025. Le {@code @BeforeEach} repousse les dossiers prêts des
 * autres tests, pour que {@code reserverPourLecture} prenne celui du test : les IT tournent en série.
 */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class ValidationDossierIT {

    private static final ReglesDeLecture REGLES = new ReglesDeLecture(3, Duration.ofSeconds(10), Duration.ofMinutes(2));
    private static final ChampsLus TROIS_ECARTS = new ChampsLus(ValeurLue.lue("DUPONT"), ValeurLue.lue("MARIE"),
            ValeurLue.lue("14 07 1990"), ValeurLue.illisible(), ValeurLue.lue("AB12CD845"), ValeurLue.lue("03 05 2033"));
    private static final String ECARTS_TRANCHES = """
            {"champs": [
              {"champ": "prenoms", "retenue": "SAISIE"},
              {"champ": "lieuDeNaissance", "retenue": "CORRECTION", "correction": "Lyon 3e (69)"},
              {"champ": "numeroDocument", "retenue": "LECTURE"}],
             "controleManuelAtteste": false}""";
    /** Valeurs d'identité saisies, lues ou corrigées : aucune ne doit apparaître dans les journaux. */
    private static final List<String> DONNEES_PERSONNELLES = List.of("Dupont", "DUPONT", "Marie", "MARIE", "Martin",
            "Lyon", "AB12CD345", "AB12CD845", "14/07/1990", "14 07 1990", "03/05/2033", "03 05 2033");

    @LocalServerPort
    private int port;

    @Autowired
    private DossiersJdbc dossiers;

    @Autowired
    private JdbcClient jdbc;

    @BeforeEach
    void mettreDeCoteLesDossiersDesAutresTests() {
        jdbc.sql("UPDATE dossier SET prochaine_tentative_ocr = '9999-12-31T00:00:00Z' WHERE statut = 'SOUMIS'").update();
        jdbc.sql("UPDATE dossier SET debut_ocr = '9999-12-31T00:00:00Z' WHERE statut = 'OCR_EN_COURS'").update();
    }

    /** Dossier déposé en 2025 avec la saisie de la démo « écarts », lu, comparé. */
    private Dossier luAvecEcarts() {
        return lu(new SaisieDate("03", "05", "2033"), Instant.parse("2025-12-19T12:00:00Z"), TROIS_ECARTS);
    }

    /**
     * Dossier déposé le 19/12/2025 dont l'expiration saisie {@code jour}/12/{@code annee}, acceptée par les règles au
     * moment {@code saisieLe}, est lue à l'identique (CONFORME) ; les autres champs comme la démo « écarts ».
     */
    private Dossier expirationConforme(String jour, String annee, Instant saisieLe) {
        ChampsLus lus = new ChampsLus(ValeurLue.lue("DUPONT"), ValeurLue.lue("MARIE"), ValeurLue.lue("14 07 1990"),
                ValeurLue.illisible(), ValeurLue.lue("AB12CD845"), ValeurLue.lue(jour + " 12 " + annee));
        return lu(new SaisieDate(jour, "12", annee), saisieLe, lus);
    }

    private Dossier lu(SaisieDate expiration, Instant saisieLe, ChampsLus lus) {
        SaisieIdentite saisie = new SaisieIdentite("Dupont", "Martin", "Marie, Louise", new SaisieDate("14", "07", "1990"),
                "Lyon (69)", "AB12CD345", expiration);
        IdentiteDeclaree identite = ((ResultatValidation.Valide) IdentiteDeclaree.valider(saisie, () -> saisieLe))
                .identite();
        IdentifiantDossier id = IdentifiantDossier.nouveau();
        PieceJointe piece = new PieceJointe(TypeDocument.PNG, 19_000, 1, new Empreinte("9".repeat(64)),
                new ReferenceStockage(id.valeur().toString()));
        Instant depot = Instant.parse("2025-12-19T09:00:00Z");
        Dossier depose = Dossier.soumettre(id, dossiers.prochainNumero(2025), depot, identite, piece);
        dossiers.enregistrer(depose);
        Dossier enCours = dossiers.reserverPourLecture(depot, 1).getFirst();
        assertThat(enCours.numero()).isEqualTo(depose.numero());
        Dossier issue = enCours.enregistrerLecture(new LectureOcr.Reussie(lus), depot.plusSeconds(2), REGLES);
        dossiers.enregistrerIssueDeLecture(issue, issue.comparer());
        return issue;
    }

    private HttpResponse<String> valider(String numero, String corps) throws IOException, InterruptedException {
        return appeler(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/agent/dossiers/" + numero
                + "/validation")).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(corps)).build());
    }

    private HttpResponse<String> appeler(HttpRequest requete) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(requete, HttpResponse.BodyHandlers.ofString());
        }
    }

    @Test
    void la_validation_des_ecarts_tranches_repond_200_puis_le_detail_et_la_liste_montrent_le_dossier_valide(
            CapturedOutput journaux) throws Exception {
        String numero = luAvecEcarts().numero().valeur();
        int avant = journaux.getAll().length();

        HttpResponse<String> reponse = valider(numero, ECARTS_TRANCHES);

        assertThat(reponse.statusCode()).isEqualTo(200);
        assertThat(reponse.headers().firstValue("Cache-Control")).contains("no-store");
        String corps = reponse.body();
        assertThat(JsonPath.<String>read(corps, "$.statut")).isEqualTo("VALIDE");
        assertThat(JsonPath.<String>read(corps, "$.valideLe")).isNotBlank();
        assertThat(JsonPath.<Integer>read(corps, "$.champsEnErreur")).isEqualTo(3);
        assertThat(JsonPath.<List<String>>read(corps, "$.champs[*].origine")).containsExactly("SAISIE", "SAISIE", "SAISIE",
                "CORRECTION", "LECTURE", "SAISIE");
        assertThat(JsonPath.<List<String>>read(corps, "$.champs[*].valeurRetenue")).containsExactly("Dupont",
                "Marie, Louise", "14/07/1990", "Lyon 3e (69)", "AB12CD845", "03/05/2033");

        String detail = appeler(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/agent/dossiers/"
                + numero)).GET().build()).body();
        assertThat(JsonPath.<String>read(detail, "$.valideLe")).isEqualTo(JsonPath.read(corps, "$.valideLe"));
        HttpResponse<String> liste = appeler(HttpRequest.newBuilder(URI.create("http://localhost:" + port
                + "/api/agent/dossiers?statut=VALIDE")).GET().build());
        assertThat(liste.statusCode()).isEqualTo(200);
        assertThat(JsonPath.<List<String>>read(liste.body(), "$[*].numero")).contains(numero);
        assertThat(JsonPath.<List<String>>read(liste.body(), "$[*].statut")).containsOnly("VALIDE");

        String journauxDeLAppel = journaux.getAll().substring(avant);
        assertThat(journauxDeLAppel).contains("Dossier " + numero + " validé : 1 correction(s), 1 lecture(s) retenue(s)")
                .doesNotContain(DONNEES_PERSONNELLES);

        HttpResponse<String> deuxieme = valider(numero, ECARTS_TRANCHES);
        assertThat(deuxieme.statusCode()).isEqualTo(409);
        assertThat(deuxieme.body()).isEqualTo("{\"erreurs\":[{\"champ\":\"statut\",\"code\":\"DOSSIER_DEJA_VALIDE\"}]}");
    }

    @Test
    void une_decision_incomplete_repond_400_par_champ_sans_rien_ecrire_ni_journaliser(CapturedOutput journaux)
            throws Exception {
        Dossier dossier = luAvecEcarts();
        int avant = journaux.getAll().length();

        HttpResponse<String> reponse = valider(dossier.numero().valeur(), """
                {"champs": [{"champ": "lieuDeNaissance", "retenue": "CORRECTION", "correction": ""},
                            {"champ": "numeroDocument", "retenue": "LECTURE"}],
                 "controleManuelAtteste": false}""");

        assertThat(reponse.statusCode()).isEqualTo(400);
        assertThat(reponse.headers().firstValue("Cache-Control")).contains("no-store");
        assertThat(reponse.body()).isEqualTo("{\"erreurs\":[{\"champ\":\"prenoms\",\"code\":\"CHOIX_OBLIGATOIRE\"},"
                + "{\"champ\":\"lieuDeNaissance\",\"code\":\"OBLIGATOIRE\"}]}");
        assertThat(jdbc.sql("SELECT statut FROM dossier WHERE id = :id").param("id", dossier.id().valeur())
                .query(String.class).single()).isEqualTo("OCR_TERMINE");
        assertThat(journaux.getAll().substring(avant)).doesNotContain(DONNEES_PERSONNELLES);
    }

    /** #144 : un champ conforme garde la saisie ; le corriger par l'API est refusé, sans rien écrire. */
    @Test
    void corriger_un_champ_conforme_repond_400_CHOIX_INATTENDU_sans_rien_ecrire() throws Exception {
        Dossier dossier = luAvecEcarts();

        HttpResponse<String> reponse = valider(dossier.numero().valeur(), """
                {"champs": [{"champ": "nomDeNaissance", "retenue": "CORRECTION", "correction": "Durand"},
                            {"champ": "prenoms", "retenue": "SAISIE"}, {"champ": "lieuDeNaissance", "retenue": "SAISIE"},
                            {"champ": "numeroDocument", "retenue": "SAISIE"}],
                 "controleManuelAtteste": false}""");

        assertThat(reponse.statusCode()).isEqualTo(400);
        assertThat(reponse.body()).isEqualTo("{\"erreurs\":[{\"champ\":\"nomDeNaissance\",\"code\":\"CHOIX_INATTENDU\"}]}");
        assertThat(jdbc.sql("SELECT statut FROM dossier WHERE id = :id").param("id", dossier.id().valeur())
                .query(String.class).single()).isEqualTo("OCR_TERMINE");
    }

    /** #144, BO cas 2 : une expiration conforme mais trop lointaine à la date de dépôt se corrige. */
    @Test
    void corriger_un_champ_conforme_refuse_au_depot_valide_le_dossier() throws Exception {
        // saisie le 20/12/2025 (10 ans pile), déposée le 19/12/2025 : trop lointaine à la date de dépôt
        Dossier dossier = expirationConforme("20", "2035", Instant.parse("2025-12-20T12:00:00Z"));

        HttpResponse<String> reponse = valider(dossier.numero().valeur(), """
                {"champs": [{"champ": "prenoms", "retenue": "SAISIE"}, {"champ": "lieuDeNaissance", "retenue": "SAISIE"},
                            {"champ": "numeroDocument", "retenue": "SAISIE"},
                            {"champ": "dateExpiration", "retenue": "CORRECTION",
                             "correction": {"jour": "19", "mois": "12", "annee": "2035"}}],
                 "controleManuelAtteste": false}""");

        assertThat(reponse.statusCode()).isEqualTo(200);
        assertThat(JsonPath.<String>read(reponse.body(), "$.champs[5].origine")).isEqualTo("CORRECTION");
        assertThat(JsonPath.<String>read(reponse.body(), "$.champs[5].valeurRetenue")).isEqualTo("19/12/2035");
    }

    /** #144, BO cas 3 : une carte expirée au dépôt reste refusée, même avec une correction. */
    @Test
    void une_carte_expiree_au_depot_repond_400_DOCUMENT_EXPIRE_meme_corrigee() throws Exception {
        Dossier dossier = expirationConforme("18", "2025", Instant.parse("2025-12-17T12:00:00Z"));

        HttpResponse<String> reponse = valider(dossier.numero().valeur(), """
                {"champs": [{"champ": "prenoms", "retenue": "SAISIE"}, {"champ": "lieuDeNaissance", "retenue": "SAISIE"},
                            {"champ": "numeroDocument", "retenue": "SAISIE"},
                            {"champ": "dateExpiration", "retenue": "CORRECTION",
                             "correction": {"jour": "03", "mois": "05", "annee": "2033"}}],
                 "controleManuelAtteste": false}""");

        assertThat(reponse.statusCode()).isEqualTo(400);
        assertThat(reponse.body()).isEqualTo("{\"erreurs\":[{\"champ\":\"dateExpiration\",\"code\":\"DOCUMENT_EXPIRE\"}]}");
    }

    @Test
    void un_dossier_inconnu_repond_404() throws Exception {
        HttpResponse<String> reponse = valider("OCR-2025-999999", "{\"champs\": [], \"controleManuelAtteste\": false}");

        assertThat(reponse.statusCode()).isEqualTo(404);
        assertThat(reponse.body()).isEqualTo("{\"erreurs\":[{\"champ\":\"numero\",\"code\":\"DOSSIER_INCONNU\"}]}");
    }
}

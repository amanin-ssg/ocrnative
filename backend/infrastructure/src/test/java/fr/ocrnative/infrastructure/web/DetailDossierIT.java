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
 * Détail agent de bout en bout côté backend (US-11.2, #115) : HTTP, cas d'usage, PostgreSQL, journaux. La base est
 * partagée : ce test crée ses dossiers dans l'année 2019. Le {@code @BeforeEach} repousse les dossiers prêts des
 * autres tests, pour que {@code reserverPourLecture} prenne celui du test : les IT tournent en série.
 */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class DetailDossierIT {

    private static final ReglesDeLecture REGLES = new ReglesDeLecture(3, Duration.ofSeconds(10), Duration.ofMinutes(2));
    private static final ChampsLus TROIS_ECARTS = new ChampsLus(ValeurLue.lue("DUPONT"), ValeurLue.lue("MARIE"),
            ValeurLue.lue("14 07 1990"), ValeurLue.illisible(), ValeurLue.lue("AB12CD845"), ValeurLue.lue("03 05 2033"));
    /** Valeurs d'identité saisies ou lues : aucune ne doit apparaître dans les journaux. */
    private static final List<String> DONNEES_PERSONNELLES = List.of("Dupont", "DUPONT", "Marie", "MARIE", "Martin",
            "Lyon", "LYON", "AB12CD345", "AB12CD845", "14/07/1990", "14 07 1990", "03/05/2033", "03 05 2033");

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

    /** Dossier déposé en 2019 avec la saisie de la démo « écarts », lu, comparé. */
    private Dossier luAvecEcarts() {
        SaisieIdentite saisie = new SaisieIdentite("Dupont", "Martin", "Marie, Louise", new SaisieDate("14", "07", "1990"),
                "Lyon (69)", "AB12CD345", new SaisieDate("03", "05", "2033"));
        IdentiteDeclaree identite = ((ResultatValidation.Valide) IdentiteDeclaree.valider(saisie,
                () -> Instant.parse("2026-12-20T12:00:00Z"))).identite();
        IdentifiantDossier id = IdentifiantDossier.nouveau();
        PieceJointe piece = new PieceJointe(TypeDocument.PNG, 19_000, 1, new Empreinte("8".repeat(64)),
                new ReferenceStockage(id.valeur().toString()));
        Instant depot = Instant.parse("2019-12-19T09:00:00Z");
        Dossier depose = Dossier.soumettre(id, dossiers.prochainNumero(2019), depot, identite, piece);
        dossiers.enregistrer(depose);
        Dossier enCours = dossiers.reserverPourLecture(depot, 1).getFirst();
        assertThat(enCours.numero()).isEqualTo(depose.numero());
        Dossier issue = enCours.enregistrerLecture(new LectureOcr.Reussie(TROIS_ECARTS), depot.plusSeconds(2), REGLES);
        dossiers.enregistrerIssueDeLecture(issue, issue.comparer());
        return issue;
    }

    private HttpResponse<String> appeler(String chemin) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + chemin)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
        }
    }

    @Test
    void le_detail_d_un_dossier_lu_avec_ecarts_arrive_en_http_sans_rien_laisser_dans_les_journaux(CapturedOutput journaux)
            throws Exception {
        Dossier dossier = luAvecEcarts();
        int avant = journaux.getAll().length();

        HttpResponse<String> reponse = appeler("/api/agent/dossiers/" + dossier.numero().valeur());

        assertThat(reponse.statusCode()).isEqualTo(200);
        assertThat(reponse.headers().firstValue("Cache-Control")).contains("no-store");
        assertThat(reponse.headers().firstValue("Content-Type")).hasValueSatisfying(
                type -> assertThat(type).startsWith("application/json"));
        String corps = reponse.body();
        assertThat(JsonPath.<String>read(corps, "$.numero")).isEqualTo(dossier.numero().valeur());
        assertThat(JsonPath.<String>read(corps, "$.statut")).isEqualTo("OCR_TERMINE");
        assertThat(JsonPath.<Boolean>read(corps, "$.comparee")).isTrue();
        assertThat(JsonPath.<Integer>read(corps, "$.champsEnErreur")).isEqualTo(3);
        assertThat(JsonPath.<String>read(corps, "$.nomDUsage")).isEqualTo("Martin");
        assertThat(JsonPath.<Object>read(corps, "$.causeEchec")).isNull();
        assertThat(JsonPath.<List<String>>read(corps, "$.champs[*].champ")).containsExactly("nomDeNaissance", "prenoms",
                "dateDeNaissance", "lieuDeNaissance", "numeroDocument", "dateExpiration");
        assertThat(JsonPath.<List<String>>read(corps, "$.champs[*].verdict")).containsExactly("CONFORME", "EN_ERREUR",
                "CONFORME", "EN_ERREUR", "EN_ERREUR", "CONFORME");
        assertThat(JsonPath.<Object>read(corps, "$.champs[3].valeurLue")).isNull();
        assertThat(JsonPath.<String>read(corps, "$.champs[1].valeurSaisie")).isEqualTo("Marie, Louise");
        assertThat(JsonPath.<String>read(corps, "$.champs[1].valeurLue")).isEqualTo("MARIE");

        String journauxDeLAppel = journaux.getAll().substring(avant);
        assertThat(journauxDeLAppel).doesNotContain(DONNEES_PERSONNELLES);
    }

    @Test
    void un_numero_inconnu_ou_mal_forme_repond_404_DOSSIER_INCONNU() throws Exception {
        for (String numero : List.of("OCR-2019-999999", "OCR-19-1")) {
            HttpResponse<String> reponse = appeler("/api/agent/dossiers/" + numero);

            assertThat(reponse.statusCode()).isEqualTo(404);
            assertThat(reponse.headers().firstValue("Cache-Control")).contains("no-store");
            assertThat(JsonPath.<List<String>>read(reponse.body(), "$.erreurs[*].code")).containsExactly("DOSSIER_INCONNU");
            assertThat(JsonPath.<List<String>>read(reponse.body(), "$.erreurs[*].champ")).containsExactly("numero");
        }
    }
}

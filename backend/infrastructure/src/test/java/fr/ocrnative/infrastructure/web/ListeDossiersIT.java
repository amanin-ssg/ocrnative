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
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.ChampsLus;
import fr.ocrnative.domain.ocr.LectureOcr;
import fr.ocrnative.domain.ocr.ValeurLue;
import fr.ocrnative.infrastructure.IntegrationTest;
import fr.ocrnative.infrastructure.persistence.DossiersJdbc;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Liste agent de bout en bout côté backend (US-10.2, #104) : HTTP, cas d'usage, PostgreSQL. La base est partagée :
 * chaque test crée ses dossiers dans une année à lui (2017, 2018) et ne regarde que celle-ci.
 */
@IntegrationTest
class ListeDossiersIT {

    private static final ReglesDeLecture REGLES = new ReglesDeLecture(3, Duration.ofSeconds(10), Duration.ofMinutes(2));
    private static final ChampsLus TROIS_ECARTS = new ChampsLus(ValeurLue.lue("DUPONT"), ValeurLue.lue("MARIE"),
            ValeurLue.lue("14 07 1990"), ValeurLue.illisible(), ValeurLue.lue("AB12CD845"), ValeurLue.lue("03 05 2033"));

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

    private Dossier depose() {
        return depose(2017);
    }

    private Dossier depose(int annee) {
        SaisieIdentite saisie = new SaisieIdentite("Dupont", "Martin", "Marie, Louise", new SaisieDate("14", "07", "1990"),
                "Lyon (69)", "AB12CD345", new SaisieDate("03", "05", "2033"));
        IdentiteDeclaree identite = ((ResultatValidation.Valide) IdentiteDeclaree.valider(saisie,
                () -> Instant.parse("2026-12-20T12:00:00Z"))).identite();
        IdentifiantDossier id = IdentifiantDossier.nouveau();
        PieceJointe piece = new PieceJointe(TypeDocument.PNG, 19_000, 1, new Empreinte("9".repeat(64)),
                new ReferenceStockage(id.valeur().toString()));
        Dossier dossier = Dossier.soumettre(id, dossiers.prochainNumero(annee),
                Instant.parse(annee + "-12-19T09:00:00Z"), identite, piece);
        dossiers.enregistrer(dossier);
        return dossier;
    }

    private void lire(LectureOcr lecture) {
        lire(2017, lecture);
    }

    private void lire(int annee, LectureOcr lecture) {
        depose(annee);
        Instant depot = Instant.parse(annee + "-12-19T09:00:00Z");
        Dossier issue = dossiers.reserverPourLecture(depot, 1).getFirst()
                .enregistrerLecture(lecture, depot.plusSeconds(2), REGLES);
        dossiers.enregistrerIssueDeLecture(issue, issue.comparer());
    }

    private HttpResponse<String> appeler(String chemin) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + chemin)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
        }
    }

    private static List<Map<String, Object>> de2017(HttpResponse<String> reponse) {
        return JsonPath.read(reponse.body(), "$[?(@.numero =~ /OCR-2017-.*/)]");
    }

    @Test
    void la_liste_renvoie_les_dossiers_avec_statut_erreurs_et_cause_sans_donnee_personnelle() throws Exception {
        lire(new LectureOcr.Echouee(CauseEchecOcr.DOCUMENT_NON_RECONNU));
        lire(new LectureOcr.Reussie(TROIS_ECARTS));
        depose();

        HttpResponse<String> reponse = appeler("/api/agent/dossiers");

        assertThat(reponse.statusCode()).isEqualTo(200);
        assertThat(reponse.headers().firstValue("Cache-Control")).contains("no-store");
        assertThat(reponse.headers().firstValue("Content-Type")).hasValueSatisfying(type ->
                assertThat(type).startsWith("application/json"));
        assertThat(de2017(reponse))
                .extracting(resume -> resume.get("numero"), resume -> resume.get("deposeLe"), resume -> resume.get("statut"),
                        resume -> resume.get("champsEnErreur"), resume -> resume.get("causeEchec"))
                .containsExactly(
                        tuple("OCR-2017-000003", "2017-12-19", "SOUMIS", null, null),
                        tuple("OCR-2017-000002", "2017-12-19", "OCR_TERMINE", 3, null),
                        tuple("OCR-2017-000001", "2017-12-19", "OCR_ECHEC", null, "DOCUMENT_NON_RECONNU"));
        assertThat(de2017(reponse)).allSatisfy(resume -> assertThat(resume)
                .containsOnlyKeys("numero", "deposeLe", "statut", "champsEnErreur", "causeEchec"));
        assertThat(reponse.body()).contains("\"champsEnErreur\":null", "\"causeEchec\":null")
                .doesNotContain("Dupont", "DUPONT", "Marie", "MARIE", "Martin", "Lyon", "AB12CD",
                        "1990-07-14", "14/07/1990", "2033-05-03", "03/05/2033");
    }

    @Test
    void le_filtre_ne_renvoie_que_le_statut_demande() throws Exception {
        lire(2018, new LectureOcr.Echouee(CauseEchecOcr.PIECE_INTROUVABLE));
        depose(2018);

        HttpResponse<String> reponse = appeler("/api/agent/dossiers?statut=OCR_ECHEC");

        assertThat(reponse.statusCode()).isEqualTo(200);
        List<String> statuts = JsonPath.read(reponse.body(), "$[*].statut");
        assertThat(statuts).isNotEmpty().containsOnly("OCR_ECHEC");
    }

    @Test
    void un_statut_inconnu_repond_400_STATUT_INCONNU() throws Exception {
        HttpResponse<String> reponse = appeler("/api/agent/dossiers?statut=VALIDE");

        assertThat(reponse.statusCode()).isEqualTo(400);
        assertThat(reponse.body()).isEqualTo("{\"erreurs\":[{\"champ\":\"statut\",\"code\":\"STATUT_INCONNU\"}]}");
    }
}

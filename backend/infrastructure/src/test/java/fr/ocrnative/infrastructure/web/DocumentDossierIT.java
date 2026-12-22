package fr.ocrnative.infrastructure.web;

import com.jayway.jsonpath.JsonPath;
import fr.ocrnative.application.port.out.StockageDocument;
import fr.ocrnative.domain.dossier.Dossier;
import fr.ocrnative.domain.dossier.Empreinte;
import fr.ocrnative.domain.dossier.IdentifiantDossier;
import fr.ocrnative.domain.dossier.PieceJointe;
import fr.ocrnative.domain.dossier.ReferenceStockage;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.identite.IdentiteDeclaree;
import fr.ocrnative.domain.identite.ResultatValidation;
import fr.ocrnative.domain.identite.SaisieDate;
import fr.ocrnative.domain.identite.SaisieIdentite;
import fr.ocrnative.infrastructure.IntegrationTest;
import fr.ocrnative.infrastructure.persistence.DossiersJdbc;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Image du document de bout en bout côté backend (US-11.3, #116) : HTTP, cas d'usage, PostgreSQL, stockage sur
 * disque, rendu PDFBox. La base est partagée : ce test crée ses dossiers dans l'année 2020. Les dossiers restent
 * SOUMIS ; la lecture de fond est désactivée pendant les tests d'intégration.
 */
@IntegrationTest
class DocumentDossierIT {

    private static final Path CARTE_ECARTS = Path.of("../../demo/cartes/carte-ecarts.png");

    @LocalServerPort
    private int port;

    @Autowired
    private DossiersJdbc dossiers;

    @Autowired
    private StockageDocument stockage;

    private Dossier depose(TypeDocument type, byte[] contenu) {
        SaisieIdentite saisie = new SaisieIdentite("Dupont", null, "Marie, Louise", new SaisieDate("14", "07", "1990"),
                "Lyon (69)", "AB12CD345", new SaisieDate("03", "05", "2033"));
        IdentiteDeclaree identite = ((ResultatValidation.Valide) IdentiteDeclaree.valider(saisie,
                () -> Instant.parse("2026-12-20T12:00:00Z"))).identite();
        IdentifiantDossier id = IdentifiantDossier.nouveau();
        ReferenceStockage reference = stockage.stocker(id, type, contenu);
        PieceJointe piece = new PieceJointe(type, contenu.length, 1, new Empreinte("7".repeat(64)), reference);
        Dossier dossier = Dossier.soumettre(id, dossiers.prochainNumero(2020), Instant.parse("2020-12-19T09:00:00Z"),
                identite, piece);
        dossiers.enregistrer(dossier);
        return dossier;
    }

    private static byte[] pdfDUnePage() throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            document.addPage(new PDPage(new PDRectangle(242.6f, 153f)));
            document.save(sortie);
            return sortie.toByteArray();
        }
    }

    private HttpResponse<byte[]> appeler(Dossier dossier) throws IOException, InterruptedException {
        return appeler(dossier.numero().valeur());
    }

    /** Avec l'en-tête Accept de l'adaptateur du front, qui demande une image. */
    private HttpResponse<byte[]> appeler(String numero) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(HttpRequest.newBuilder(
                            URI.create("http://localhost:" + port + "/api/agent/dossiers/" + numero + "/document"))
                    .header("Accept", "image/png, image/jpeg").GET().build(), HttpResponse.BodyHandlers.ofByteArray());
        }
    }

    private static void enTetesDeSecurite(HttpResponse<byte[]> reponse) {
        assertThat(reponse.headers().firstValue("Cache-Control")).contains("no-store");
        assertThat(reponse.headers().firstValue("X-Content-Type-Options")).contains("nosniff");
    }

    @Test
    void une_image_deposee_est_renvoyee_octet_pour_octet() throws Exception {
        byte[] carte = Files.readAllBytes(CARTE_ECARTS);
        Dossier dossier = depose(TypeDocument.PNG, carte);

        HttpResponse<byte[]> reponse = appeler(dossier);

        assertThat(reponse.statusCode()).isEqualTo(200);
        assertThat(reponse.headers().firstValue("Content-Type")).contains("image/png");
        assertThat(reponse.headers().firstValue("Content-Disposition")).contains("inline");
        enTetesDeSecurite(reponse);
        assertThat(reponse.body()).isEqualTo(carte);
    }

    @Test
    void un_pdf_est_renvoye_comme_une_image_png_non_vide() throws Exception {
        Dossier dossier = depose(TypeDocument.PDF, pdfDUnePage());

        HttpResponse<byte[]> reponse = appeler(dossier);

        assertThat(reponse.statusCode()).isEqualTo(200);
        assertThat(reponse.headers().firstValue("Content-Type")).contains("image/png");
        enTetesDeSecurite(reponse);
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(reponse.body()));
        assertThat(image).isNotNull();
        assertThat(image.getWidth()).isPositive();
    }

    @Test
    void un_fichier_disparu_du_stockage_repond_404_PIECE_INTROUVABLE() throws Exception {
        Dossier dossier = depose(TypeDocument.PNG, Files.readAllBytes(CARTE_ECARTS));
        stockage.supprimer(dossier.piece().reference());

        HttpResponse<byte[]> reponse = appeler(dossier);

        assertThat(reponse.statusCode()).isEqualTo(404);
        enTetesDeSecurite(reponse);
        String corps = new String(reponse.body(), StandardCharsets.UTF_8);
        assertThat(JsonPath.<List<String>>read(corps, "$.erreurs[*].code")).containsExactly("PIECE_INTROUVABLE");
        assertThat(JsonPath.<List<String>>read(corps, "$.erreurs[*].champ")).containsExactly("document");
    }

    @Test
    void un_dossier_inconnu_repond_404_DOSSIER_INCONNU() throws Exception {
        HttpResponse<byte[]> reponse = appeler("OCR-2020-999999");

        assertThat(reponse.statusCode()).isEqualTo(404);
        assertThat(JsonPath.<List<String>>read(new String(reponse.body(), StandardCharsets.UTF_8), "$.erreurs[*].code"))
                .containsExactly("DOSSIER_INCONNU");
    }
}

package fr.ocrnative.infrastructure.web;

import com.jayway.jsonpath.JsonPath;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.infrastructure.IntegrationTest;
import fr.ocrnative.infrastructure.persistence.DossiersJdbc;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Dépôt réel de bout en bout côté backend : HTTP multipart, cas d'usage, PostgreSQL, disque et limite de taille.
 */
@IntegrationTest
class DepotDossierIT {

    private static final int DIX_MO = 10 * 1024 * 1024;
    private static final int DOUZE_MO = 12 * 1024 * 1024;

    @LocalServerPort
    private int port;

    @Autowired
    private DossiersJdbc dossiers;

    @Autowired
    private JdbcClient jdbc;

    @Value("${ocrnative.documents.repertoire}")
    private Path documents;

    private static String identite() {
        LocalDate expiration = LocalDate.now().plusYears(5);
        return """
                {"nomDeNaissance": "Dupont", "nomDUsage": "", "prenoms": "Marie",
                 "dateDeNaissance": {"jour": "14", "mois": "07", "annee": "1990"},
                 "lieuDeNaissance": "Lyon (69)", "numeroDocument": "AB12CD345",
                 "dateExpiration": {"jour": "%d", "mois": "%d", "annee": "%d"}}"""
                .formatted(expiration.getDayOfMonth(), expiration.getMonthValue(), expiration.getYear());
    }

    @Test
    void un_depot_valide_cree_le_dossier_et_stocke_le_fichier() throws Exception {
        byte[] jpeg = jpeg();

        HttpResponse<String> reponse = deposer(identite(), "carte.jpg", jpeg);

        assertThat(reponse.statusCode()).isEqualTo(201);
        String numero = JsonPath.read(reponse.body(), "$.numero");
        assertThat(numero).matches("OCR-\\d{4}-\\d{6}");
        assertThat(reponse.headers().firstValue("Location")).contains("/api/dossiers/" + numero);
        NumeroDossier lu = new NumeroDossier(Integer.parseInt(numero.substring(4, 8)), Integer.parseInt(numero.substring(9)));
        var dossier = dossiers.parNumero(lu).orElseThrow();
        assertThat(Files.readAllBytes(documents.resolve(dossier.piece().reference().valeur()))).isEqualTo(jpeg);
        assertThat(dossier.piece().reference().valeur()).isEqualTo(dossier.id().valeur().toString());
    }

    @Test
    void un_pdf_de_deux_pages_est_refuse_en_400() throws Exception {
        HttpResponse<String> reponse = deposer(identite(), "carte.pdf", pdf(2));

        assertThat(reponse.statusCode()).isEqualTo(400);
        assertThat(reponse.body()).isEqualToIgnoringWhitespace("""
                {"erreurs":[{"champ":"fichier","code":"PDF_PLUSIEURS_PAGES"}]}""");
    }

    @Test
    void sans_fichier_le_depot_est_refuse_avec_fichier_obligatoire() throws Exception {
        HttpResponse<String> reponse = deposer(identite(), null, null);

        assertThat(reponse.statusCode()).isEqualTo(400);
        assertThat(reponse.body()).isEqualToIgnoringWhitespace("""
                {"erreurs":[{"champ":"fichier","code":"FICHIER_OBLIGATOIRE"}]}""");
    }

    @Test
    void un_fichier_de_12_mo_est_refuse_en_413_sans_creer_de_dossier() throws Exception {
        long avant = nombreDeDossiers();

        HttpResponse<String> reponse = deposer(identite(), "carte.jpg", new byte[DOUZE_MO]);

        assertThat(reponse.statusCode()).isEqualTo(413);
        assertThat(reponse.body()).isEqualToIgnoringWhitespace("""
                {"erreurs":[{"champ":"fichier","code":"FICHIER_TROP_LOURD"}]}""");
        assertThat(nombreDeDossiers()).isEqualTo(avant);
    }

    @Test
    void la_limite_est_exacte_10_mo_plus_un_octet_donne_413() throws Exception {
        HttpResponse<String> reponse = deposer(identite(), "carte.jpg", new byte[DIX_MO + 1]);

        assertThat(reponse.statusCode()).isEqualTo(413);
    }

    @Test
    void un_fichier_de_10_mo_exactement_passe_la_limite_de_taille() throws Exception {
        HttpResponse<String> reponse = deposer(identite(), "carte.jpg", new byte[DIX_MO]);

        assertThat(reponse.statusCode()).isEqualTo(400);
        assertThat(reponse.body()).isEqualToIgnoringWhitespace("""
                {"erreurs":[{"champ":"fichier","code":"FORMAT_NON_ACCEPTE"}]}""");
    }

    @Test
    void un_multipart_tronque_donne_400_requete_mal_formee() throws Exception {
        String frontiere = "----ocrnative" + UUID.randomUUID();
        byte[] tronque = ("--" + frontiere + "\r\nContent-Disposition: form-data; name=\"identite\"\r\n"
                + "Content-Type: application/json\r\n\r\n{\"nomDeNa").getBytes(StandardCharsets.UTF_8);

        HttpResponse<String> reponse = envoyer(frontiere, tronque);

        assertThat(reponse.statusCode()).isEqualTo(400);
        assertThat(reponse.body()).isEqualToIgnoringWhitespace("""
                {"message":"Requête mal formée"}""");
    }

    private long nombreDeDossiers() {
        return jdbc.sql("SELECT count(*) FROM dossier").query(Long.class).single();
    }

    private HttpResponse<String> deposer(String identite, String nomFichier, byte[] fichier)
            throws IOException, InterruptedException {
        String frontiere = "----ocrnative" + UUID.randomUUID();
        ByteArrayOutputStream corps = new ByteArrayOutputStream();
        corps.writeBytes(("--" + frontiere + "\r\nContent-Disposition: form-data; name=\"identite\"\r\n"
                + "Content-Type: application/json\r\n\r\n" + identite + "\r\n").getBytes(StandardCharsets.UTF_8));
        if (fichier != null) {
            corps.writeBytes(("--" + frontiere + "\r\nContent-Disposition: form-data; name=\"fichier\"; filename=\""
                    + nomFichier + "\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            corps.writeBytes(fichier);
            corps.writeBytes("\r\n".getBytes(StandardCharsets.UTF_8));
        }
        corps.writeBytes(("--" + frontiere + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return envoyer(frontiere, corps.toByteArray());
    }

    private HttpResponse<String> envoyer(String frontiere, byte[] corps) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest requete = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/dossiers"))
                    .header("Content-Type", "multipart/form-data; boundary=" + frontiere)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(corps))
                    .build();
            return client.send(requete, HttpResponse.BodyHandlers.ofString());
        }
    }

    private static byte[] jpeg() throws IOException {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(40, 25, BufferedImage.TYPE_INT_RGB), "jpg", sortie);
        return sortie.toByteArray();
    }

    private static byte[] pdf(int pages) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            for (int page = 0; page < pages; page++) {
                document.addPage(new PDPage());
            }
            document.save(sortie);
            return sortie.toByteArray();
        }
    }
}

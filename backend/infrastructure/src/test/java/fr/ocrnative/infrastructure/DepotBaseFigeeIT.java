package fr.ocrnative.infrastructure;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.annotation.DirtiesContext;
import org.testcontainers.postgresql.PostgreSQLContainer;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Base qui ne répond plus (machine figée, réseau coupé) : le dépôt échoue en 500 en 5 s environ, au délai de
 * connexion de l'application (arbitrage BO de #58), et non au bout des 30 s par défaut de Hikari.
 *
 * <p>Le conteneur est mis en pause, pas arrêté : un conteneur arrêté ferme son port et l'échec serait immédiat,
 * quel que soit le délai. Ce test a donc son propre conteneur et son propre contexte Spring, détruit à la fin.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        // comme IntegrationTest : le répertoire de production n'est pas accessible en écriture en CI
        properties = "ocrnative.documents.repertoire=${java.io.tmpdir}/ocrnative-it-documents")
@DirtiesContext
class DepotBaseFigeeIT {

    @TestConfiguration(proxyBeanMethods = false)
    static class DedicatedPostgres {

        @Bean
        @ServiceConnection
        PostgreSQLContainer dedicatedPostgresContainer() {
            return new PostgreSQLContainer(PostgresTestcontainersConfiguration.POSTGRES_IMAGE);
        }
    }

    @LocalServerPort
    private int port;

    @Autowired
    private PostgreSQLContainer postgres;

    @Test
    void un_depot_echoue_en_500_en_5_s_environ_quand_la_base_ne_repond_plus() throws Exception {
        byte[] corps = depotValide();
        // comme en démo, où le contrôle de santé l'a déjà ouvert : le pool a des connexions établies
        assertThat(deposer(corps).statusCode()).isEqualTo(201);
        postgres.getDockerClient().pauseContainerCmd(postgres.getContainerId()).exec();
        try {
            Instant debut = Instant.now();
            HttpResponse<String> reponse = deposer(corps);
            Duration duree = Duration.between(debut, Instant.now());

            assertThat(reponse.statusCode()).isEqualTo(500);
            assertThat(reponse.body()).isEqualToIgnoringWhitespace("""
                    {"message":"Erreur interne, réessayez plus tard"}""");
            assertThat(duree).isBetween(Duration.ofSeconds(4), Duration.ofSeconds(10));
        } finally {
            postgres.getDockerClient().unpauseContainerCmd(postgres.getContainerId()).exec();
        }
    }

    private static final String FRONTIERE = "----ocrnative-base-figee";

    private HttpResponse<String> deposer(byte[] corps) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest requete = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/dossiers"))
                    .header("Content-Type", "multipart/form-data; boundary=" + FRONTIERE)
                    .timeout(Duration.ofSeconds(40))
                    .POST(HttpRequest.BodyPublishers.ofByteArray(corps))
                    .build();
            return client.send(requete, HttpResponse.BodyHandlers.ofString());
        }
    }

    private static byte[] depotValide() throws IOException {
        LocalDate expiration = LocalDate.now().plusYears(5);
        String identite = """
                {"nomDeNaissance": "Dupont", "nomDUsage": "", "prenoms": "Marie",
                 "dateDeNaissance": {"jour": "14", "mois": "07", "annee": "1990"},
                 "lieuDeNaissance": "Lyon (69)", "numeroDocument": "AB12CD345",
                 "dateExpiration": {"jour": "%d", "mois": "%d", "annee": "%d"}}"""
                .formatted(expiration.getDayOfMonth(), expiration.getMonthValue(), expiration.getYear());
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(40, 25, BufferedImage.TYPE_INT_RGB), "jpg", jpeg);
        ByteArrayOutputStream corps = new ByteArrayOutputStream();
        corps.writeBytes(("--" + FRONTIERE + "\r\nContent-Disposition: form-data; name=\"identite\"\r\n"
                + "Content-Type: application/json\r\n\r\n" + identite + "\r\n--" + FRONTIERE
                + "\r\nContent-Disposition: form-data; name=\"fichier\"; filename=\"carte.jpg\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        corps.writeBytes(jpeg.toByteArray());
        corps.writeBytes(("\r\n--" + FRONTIERE + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return corps.toByteArray();
    }
}

package fr.ocrnative.infrastructure;

import com.jayway.jsonpath.JsonPath;
import com.zaxxer.hikari.HikariDataSource;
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
import javax.sql.DataSource;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Base arrêtée : la santé publique passe à DOWN, et un dépôt échoue en 500 sans attendre les 30 s par défaut de
 * Hikari : la connexion abandonne au bout de 5 s (arbitrage BO de #58).
 *
 * <p>Ce test arrête sa base : il a donc son propre conteneur et son propre contexte Spring, détruit à la fin,
 * pour ne pas casser le conteneur partagé des autres tests d'intégration ({@link IntegrationTest}).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DirtiesContext
class HealthEndpointDatabaseDownIT {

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

    @Autowired
    private DataSource dataSource;

    @Test
    void reports_down_when_the_database_is_stopped() throws IOException, InterruptedException {
        postgres.stop();

        HttpResponse<String> response;
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/actuator/health"))
                    .GET()
                    .build();
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        }

        assertThat(response.statusCode()).isEqualTo(503);
        assertThat(JsonPath.parse(response.body()).read("$.status", String.class)).isEqualTo("DOWN");
    }

    @Test
    void la_connexion_a_la_base_abandonne_au_bout_de_5_s() {
        assertThat(((HikariDataSource) dataSource).getConnectionTimeout()).isEqualTo(5_000);
    }

    @Test
    void un_depot_echoue_en_500_en_5_s_environ_quand_la_base_est_arretee() throws IOException, InterruptedException {
        postgres.stop();
        String frontiere = "----ocrnative-base-arretee";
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
        corps.writeBytes(("--" + frontiere + "\r\nContent-Disposition: form-data; name=\"identite\"\r\n"
                + "Content-Type: application/json\r\n\r\n" + identite + "\r\n--" + frontiere
                + "\r\nContent-Disposition: form-data; name=\"fichier\"; filename=\"carte.jpg\"\r\n"
                + "Content-Type: image/jpeg\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        corps.writeBytes(jpeg.toByteArray());
        corps.writeBytes(("\r\n--" + frontiere + "--\r\n").getBytes(StandardCharsets.UTF_8));

        Instant debut = Instant.now();
        HttpResponse<String> response;
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/dossiers"))
                    .header("Content-Type", "multipart/form-data; boundary=" + frontiere)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(corps.toByteArray()))
                    .build();
            response = client.send(request, HttpResponse.BodyHandlers.ofString());
        }
        Duration duree = Duration.between(debut, Instant.now());

        assertThat(response.statusCode()).isEqualTo(500);
        assertThat(response.body()).isEqualToIgnoringWhitespace("""
                {"message":"Erreur interne, réessayez plus tard"}""");
        assertThat(duree).isLessThan(Duration.ofSeconds(10));
    }
}

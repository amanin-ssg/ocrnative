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

import javax.sql.DataSource;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Base arrêtée : la santé publique passe à DOWN. Vérifie aussi le délai de connexion de l'application (5 s,
 * arbitrage BO de #58) ; son effet sur une base figée est mesuré par {@link DepotBaseFigeeIT}.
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
}

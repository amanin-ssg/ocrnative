package fr.ocrnative.infrastructure;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class HealthEndpointIT {

    @LocalServerPort
    private int port;

    @Test
    void reports_the_application_as_up_without_exposing_its_components() throws IOException, InterruptedException {
        HttpResponse<String> response = get("/actuator/health");

        assertThat(response.statusCode()).isEqualTo(200);
        DocumentContext health = JsonPath.parse(response.body());
        assertThat(health.read("$.status", String.class)).isEqualTo("UP");
        // La santé est publique (via nginx) : on n'expose pas le détail des composants.
        assertThat(health.read("$", Map.class)).containsOnlyKeys("status");
    }

    private HttpResponse<String> get(String path) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
            return client.send(request, HttpResponse.BodyHandlers.ofString());
        }
    }
}

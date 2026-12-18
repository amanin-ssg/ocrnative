package fr.ocrnative.infrastructure;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * PostgreSQL éphémère pour les tests d'intégration, branché par {@code @ServiceConnection}.
 *
 * <p>L'image est lue dans le {@code docker-compose.yml} de la démo, source unique de la version de PostgreSQL.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestcontainersConfiguration {

    static final DockerImageName POSTGRES_IMAGE = DockerImageName.parse(
            ComposeImageReader.imageOf(ComposeImageReader.demoComposeFile(), "postgres"));

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(POSTGRES_IMAGE);
    }
}

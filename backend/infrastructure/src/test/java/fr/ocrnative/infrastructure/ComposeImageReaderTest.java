package fr.ocrnative.infrastructure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class ComposeImageReaderTest {

    @TempDir
    Path dossier;

    @Test
    void reads_the_image_of_a_service() throws IOException {
        Path compose = compose("""
                services:
                  postgres:
                    image: postgres:42-alpine
                  backend:
                    build: ./backend
                """);

        assertThat(ComposeImageReader.imageOf(compose, "postgres")).isEqualTo("postgres:42-alpine");
    }

    @Test
    void fails_clearly_when_the_service_is_missing() throws IOException {
        Path compose = compose("""
                services:
                  backend:
                    build: ./backend
                """);

        assertThatIllegalStateException()
                .isThrownBy(() -> ComposeImageReader.imageOf(compose, "postgres"))
                .withMessageContaining("service « postgres » introuvable")
                .withMessageContaining(compose.toString());
    }

    @Test
    void fails_clearly_when_the_service_has_no_image() throws IOException {
        Path compose = compose("""
                services:
                  postgres:
                    build: ./postgres
                """);

        assertThatIllegalStateException()
                .isThrownBy(() -> ComposeImageReader.imageOf(compose, "postgres"))
                .withMessageContaining("pas d'image");
    }

    @Test
    void refuses_an_interpolated_image() throws IOException {
        Path compose = compose("""
                services:
                  postgres:
                    image: postgres:${POSTGRES_VERSION:-17}-alpine
                """);

        assertThatIllegalStateException()
                .isThrownBy(() -> ComposeImageReader.imageOf(compose, "postgres"))
                .withMessageContaining("interpolée")
                .withMessageContaining("postgres:${POSTGRES_VERSION:-17}-alpine");
    }

    @Test
    void finds_the_demo_compose_file_from_the_module_directory() {
        Path compose = ComposeImageReader.demoComposeFile();

        assertThat(compose).isRegularFile().hasFileName("docker-compose.yml");
        assertThat(compose.getParent().resolve("backend")).isDirectory();
    }

    private Path compose(String contenu) throws IOException {
        return Files.writeString(dossier.resolve("docker-compose.yml"), contenu);
    }
}

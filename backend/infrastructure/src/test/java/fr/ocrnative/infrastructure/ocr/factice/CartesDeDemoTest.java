package fr.ocrnative.infrastructure.ocr.factice;

import fr.ocrnative.domain.dossier.Empreinte;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import static fr.ocrnative.infrastructure.ocr.factice.OcrFacticeTest.CARTES;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Les images de démo et la table des empreintes restent d'accord : une image régénérée sans mettre la table à jour
 * ne donnerait plus son cas, mais le cas par défaut, sans que personne ne le voie.
 */
class CartesDeDemoTest {

    private static Map<String, Path> imagesParEmpreinte() throws IOException {
        Map<String, Path> images = new HashMap<>();
        try (Stream<Path> fichiers = Files.list(CARTES)) {
            for (Path image : fichiers.filter(fichier -> fichier.toString().endsWith(".png")).toList()) {
                images.put(Empreinte.de(Files.readAllBytes(image)).sha256(), image);
            }
        }
        return images;
    }

    @Test
    void chaque_image_de_demo_a_son_empreinte_et_chaque_empreinte_son_image() throws IOException {
        JsonNode table;
        try (InputStream entree = getClass().getResourceAsStream("/ocr-factice/correspondances.json")) {
            table = JsonMapper.builder().build().readTree(entree);
        }
        Map<String, Path> images = imagesParEmpreinte();

        assertThat(images).hasSize(3);
        assertThat(table.propertyNames()).containsExactlyInAnyOrderElementsOf(images.keySet());
        images.forEach((empreinte, image) -> assertThat(table.get(empreinte).get("image").asString())
                .as("image de l'empreinte %s", empreinte)
                .isEqualTo(image.getFileName().toString()));
    }

    @Test
    void les_images_de_demo_sont_legeres() throws IOException {
        for (Path image : imagesParEmpreinte().values()) {
            assertThat(Files.size(image)).as(image.toString()).isLessThan(200 * 1024);
        }
    }
}

package fr.ocrnative.infrastructure;

import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * Lit l'image d'un service dans un fichier docker-compose.
 *
 * <p>Le {@code docker-compose.yml} de la démo est la source unique de la version de PostgreSQL :
 * les tests d'intégration démarrent la même image que la démo.
 */
final class ComposeImageReader {

    private static final String DEMO_COMPOSE = "docker-compose.yml";

    private ComposeImageReader() {
    }

    /** Image du service, écrite en dur : une image interpolée ({@code ${…}}) ne peut pas être lue ici. */
    static String imageOf(Path compose, String service) {
        Map<?, ?> services = asMap(load(compose).get("services"));
        Map<?, ?> definition = asMap(services.get(service));
        if (definition.isEmpty()) {
            throw new IllegalStateException("service « %s » introuvable dans %s".formatted(service, compose));
        }
        if (!(definition.get("image") instanceof String image) || image.isBlank()) {
            throw new IllegalStateException("le service « %s » n'a pas d'image dans %s".formatted(service, compose));
        }
        if (image.contains("${")) {
            throw new IllegalStateException(
                    "l'image du service « %s » est interpolée (%s) dans %s : écrivez-la en dur, elle sert aussi aux tests"
                            .formatted(service, image, compose));
        }
        return image;
    }

    /** Noms des variables d'environnement d'un service (forme « clé: valeur » de {@code environment}). */
    static java.util.Set<String> environmentOf(Path compose, String service) {
        Map<?, ?> definition = asMap(asMap(load(compose).get("services")).get(service));
        if (definition.isEmpty()) {
            throw new IllegalStateException("service « %s » introuvable dans %s".formatted(service, compose));
        }
        java.util.Set<String> noms = new java.util.TreeSet<>();
        asMap(definition.get("environment")).keySet().forEach(nom -> noms.add(String.valueOf(nom)));
        return noms;
    }

    /** Le docker-compose.yml de la démo, à la racine du dépôt, cherché en remontant depuis le dossier courant. */
    static Path demoComposeFile() {
        for (Path dossier = Path.of("").toAbsolutePath(); dossier != null; dossier = dossier.getParent()) {
            Path candidat = dossier.resolve(DEMO_COMPOSE);
            if (Files.isRegularFile(candidat)) {
                return candidat;
            }
        }
        throw new IllegalStateException(
                "%s introuvable en remontant depuis %s".formatted(DEMO_COMPOSE, Path.of("").toAbsolutePath()));
    }

    private static Map<?, ?> load(Path compose) {
        try (Reader reader = Files.newBufferedReader(compose)) {
            return asMap(new Yaml().load(reader));
        } catch (IOException e) {
            throw new UncheckedIOException("lecture impossible de " + compose, e);
        }
    }

    private static Map<?, ?> asMap(Object valeur) {
        return valeur instanceof Map<?, ?> map ? map : Map.of();
    }
}

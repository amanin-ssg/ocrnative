package fr.ocrnative.infrastructure;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Configuration commune des tests d'intégration ({@code *IT}) : application démarrée sur un port aléatoire,
 * PostgreSQL fourni par Testcontainers. Une seule configuration permet au cache de contexte Spring
 * de partager le même contexte, donc le même conteneur, entre tous les tests d'intégration.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                // pièces déposées dans un répertoire temporaire, partagé par tous les tests d'intégration
                "ocrnative.documents.repertoire=${java.io.tmpdir}/ocrnative-it-documents",
                // traitement OCR arrêté : les tests ne dépendent pas de son rythme ; ceux qui le visent l'activent
                "ocrnative.ocr.traitement.actif=false"})
@Import(PostgresTestcontainersConfiguration.class)
public @interface IntegrationTest {
}

package fr.ocrnative.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Vérifie les règles de l'architecture hexagonale sur le code de production.
 */
class HexagonalArchitectureTest {

    private static final String BASE_PACKAGE = "fr.ocrnative";

    private static JavaClasses productionClasses;

    @BeforeAll
    static void importProductionClasses() {
        productionClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(BASE_PACKAGE);
    }

    @Test
    void domain_does_not_depend_on_frameworks() {
        HexagonalArchitectureRules.domainDoesNotDependOnFrameworks(BASE_PACKAGE).check(productionClasses);
    }

    @Test
    void domain_does_not_depend_on_outer_layers() {
        HexagonalArchitectureRules.domainDoesNotDependOnOuterLayers(BASE_PACKAGE).check(productionClasses);
    }

    @Test
    void application_does_not_depend_on_infrastructure() {
        HexagonalArchitectureRules.applicationDoesNotDependOnInfrastructure(BASE_PACKAGE).check(productionClasses);
    }
}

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
    void domain_only_depends_on_the_jdk_and_itself() {
        HexagonalArchitectureRules.domainOnlyDependsOnJdkAndItself(BASE_PACKAGE).check(productionClasses);
    }

    @Test
    void application_does_not_depend_on_infrastructure() {
        HexagonalArchitectureRules.applicationDoesNotDependOnInfrastructure(BASE_PACKAGE).check(productionClasses);
    }

    @Test
    void the_pdf_library_stays_in_the_infrastructure() {
        HexagonalArchitectureRules.pdfLibraryStaysInTheInfrastructure(BASE_PACKAGE).check(productionClasses);
    }

    @Test
    void web_adapters_use_the_application_only_through_inbound_ports() {
        HexagonalArchitectureRules.webAdaptersUseApplicationOnlyThroughInboundPorts(BASE_PACKAGE).check(productionClasses);
    }

    @Test
    void ocr_adapters_reside_in_the_infrastructure() {
        HexagonalArchitectureRules.ocrAdaptersResideInTheInfrastructure(BASE_PACKAGE).check(productionClasses);
    }

    @Test
    void ocr_adapters_are_known_only_by_the_ocr_package() {
        HexagonalArchitectureRules.ocrAdaptersAreKnownOnlyByTheOcrPackage(BASE_PACKAGE).check(productionClasses);
    }
}

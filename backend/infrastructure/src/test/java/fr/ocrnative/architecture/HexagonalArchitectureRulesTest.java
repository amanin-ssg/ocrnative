package fr.ocrnative.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests négatifs : prouve que les règles échouent sur des classes volontairement fautives,
 * et qu'elles refusent un domaine ou une application vides (donc mal placés).
 */
class HexagonalArchitectureRulesTest {

    private static final String FIXTURE_PACKAGE = "fr.ocrnative.architecture.fixture";

    private final JavaClasses fixtureClasses = new ClassFileImporter().importPackages(FIXTURE_PACKAGE);

    @Test
    void rejects_a_domain_class_that_imports_spring() {
        assertThatThrownBy(() -> HexagonalArchitectureRules.domainOnlyDependsOnJdkAndItself(FIXTURE_PACKAGE)
                .check(fixtureClasses))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("DomainClassUsingSpring")
                .hasMessageContaining("org.springframework");
    }

    @Test
    void rejects_a_domain_class_that_imports_jakarta() {
        assertThatThrownBy(() -> HexagonalArchitectureRules.domainOnlyDependsOnJdkAndItself(FIXTURE_PACKAGE)
                .check(fixtureClasses))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("DomainClassUsingJakarta")
                .hasMessageContaining("jakarta.");
    }

    @Test
    void rejects_a_domain_class_that_imports_any_third_party_library() {
        assertThatThrownBy(() -> HexagonalArchitectureRules.domainOnlyDependsOnJdkAndItself(FIXTURE_PACKAGE)
                .check(fixtureClasses))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("DomainClassUsingJackson")
                .hasMessageContaining("com.fasterxml.jackson");
    }

    @Test
    void rejects_a_domain_class_that_depends_on_infrastructure() {
        assertThatThrownBy(() -> HexagonalArchitectureRules.domainOnlyDependsOnJdkAndItself(FIXTURE_PACKAGE)
                .check(fixtureClasses))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("DomainClassUsingInfrastructure")
                .hasMessageContaining("InfrastructureAdapter");
    }

    @Test
    void rejects_an_application_class_that_depends_on_infrastructure() {
        assertThatThrownBy(() -> HexagonalArchitectureRules.applicationDoesNotDependOnInfrastructure(FIXTURE_PACKAGE)
                .check(fixtureClasses))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("ApplicationClassUsingInfrastructure")
                .hasMessageContaining("InfrastructureAdapter");
    }

    @Test
    void rejects_an_application_class_that_uses_pdfbox() {
        assertThatThrownBy(() -> HexagonalArchitectureRules.pdfLibraryStaysInTheInfrastructure(FIXTURE_PACKAGE)
                .check(fixtureClasses))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("ApplicationClassUsingPdfBox")
                .hasMessageContaining("org.apache.pdfbox");
    }

    @Test
    void rejects_a_web_adapter_that_bypasses_the_inbound_ports() {
        assertThatThrownBy(() -> HexagonalArchitectureRules.webAdaptersUseApplicationOnlyThroughInboundPorts(FIXTURE_PACKAGE)
                .check(fixtureClasses))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("WebAdapterUsingApplicationService");
    }

    @Test
    void rejects_an_ocr_adapter_outside_the_infrastructure() {
        assertThatThrownBy(() -> HexagonalArchitectureRules.ocrAdaptersResideInTheInfrastructure(FIXTURE_PACKAGE)
                .check(fixtureClasses))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("OcrAdapterInTheApplication");
    }

    @Test
    void rejects_a_class_outside_the_ocr_package_that_knows_an_ocr_adapter() {
        assertThatThrownBy(() -> HexagonalArchitectureRules.ocrAdaptersAreKnownOnlyByTheOcrPackage(FIXTURE_PACKAGE)
                .check(fixtureClasses))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("WebAdapterUsingOcrAdapter")
                .hasMessageNotContaining("OcrAdapterInTheApplication");
    }

    @Test
    void rejects_an_empty_domain_so_that_a_misplaced_domain_is_not_silently_skipped() {
        JavaClasses noClasses = new ClassFileImporter().importPackages("fr.ocrnative.architecture.fixture.empty");

        assertThatThrownBy(() -> HexagonalArchitectureRules.domainOnlyDependsOnJdkAndItself(FIXTURE_PACKAGE + ".empty")
                .check(noClasses))
                .isInstanceOf(AssertionError.class);
    }

    @Test
    void rejects_an_empty_application_so_that_a_misplaced_application_is_not_silently_skipped() {
        JavaClasses noClasses = new ClassFileImporter().importPackages("fr.ocrnative.architecture.fixture.empty");

        assertThatThrownBy(() -> HexagonalArchitectureRules.applicationDoesNotDependOnInfrastructure(FIXTURE_PACKAGE + ".empty")
                .check(noClasses))
                .isInstanceOf(AssertionError.class);
    }
}

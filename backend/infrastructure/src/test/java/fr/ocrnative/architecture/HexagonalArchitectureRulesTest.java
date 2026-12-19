package fr.ocrnative.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests négatifs : prouve que les règles échouent sur des classes volontairement fautives,
 * qu'elles refusent un domaine vide (donc mal placé)
 * et tolèrent une application encore vide.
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
    void rejects_an_empty_domain_so_that_a_misplaced_domain_is_not_silently_skipped() {
        JavaClasses noClasses = new ClassFileImporter().importPackages("fr.ocrnative.architecture.fixture.empty");

        assertThatThrownBy(() -> HexagonalArchitectureRules.domainOnlyDependsOnJdkAndItself(FIXTURE_PACKAGE + ".empty")
                .check(noClasses))
                .isInstanceOf(AssertionError.class);
    }

    @Test
    void accepts_an_application_layer_that_is_still_empty() {
        JavaClasses noClasses = new ClassFileImporter().importPackages("fr.ocrnative.architecture.fixture.empty");

        assertThatCode(() -> HexagonalArchitectureRules.applicationDoesNotDependOnInfrastructure(FIXTURE_PACKAGE + ".empty")
                .check(noClasses))
                .doesNotThrowAnyException();
    }
}

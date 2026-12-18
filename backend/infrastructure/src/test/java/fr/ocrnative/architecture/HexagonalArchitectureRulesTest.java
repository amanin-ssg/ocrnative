package fr.ocrnative.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests négatifs : prouve que les règles échouent sur des classes volontairement fautives,
 * et qu'elles tolèrent des couches encore vides.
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
    void accepts_layers_that_are_still_empty() {
        JavaClasses noClasses = new ClassFileImporter().importPackages("fr.ocrnative.architecture.fixture.empty");

        assertThatCode(() -> {
            HexagonalArchitectureRules.domainOnlyDependsOnJdkAndItself(FIXTURE_PACKAGE + ".empty").check(noClasses);
            HexagonalArchitectureRules.applicationDoesNotDependOnInfrastructure(FIXTURE_PACKAGE + ".empty").check(noClasses);
        }).doesNotThrowAnyException();
    }
}

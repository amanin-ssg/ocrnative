package fr.ocrnative.architecture;

import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Règles de l'architecture hexagonale, paramétrées par le paquet racine
 * pour pouvoir être éprouvées sur des classes volontairement fautives.
 *
 * <p>{@code allowEmptyShould(true)} : le domaine et l'application sont encore vides
 * au démarrage du projet ; les règles ne doivent pas échouer pour autant.
 */
final class HexagonalArchitectureRules {

    private HexagonalArchitectureRules() {
    }

    static ArchRule domainDoesNotDependOnFrameworks(String basePackage) {
        return noClasses()
                .that().resideInAPackage(domain(basePackage))
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework..",
                        "jakarta..",
                        "javax.persistence..")
                .as("le domaine ne dépend ni de Spring, ni de Jakarta/JPA")
                .allowEmptyShould(true);
    }

    static ArchRule domainDoesNotDependOnOuterLayers(String basePackage) {
        return noClasses()
                .that().resideInAPackage(domain(basePackage))
                .should().dependOnClassesThat().resideInAnyPackage(
                        application(basePackage),
                        infrastructure(basePackage))
                .as("le domaine ne dépend ni de l'application, ni de l'infrastructure")
                .allowEmptyShould(true);
    }

    static ArchRule applicationDoesNotDependOnInfrastructure(String basePackage) {
        return noClasses()
                .that().resideInAPackage(application(basePackage))
                .should().dependOnClassesThat().resideInAPackage(infrastructure(basePackage))
                .as("l'application ne dépend pas de l'infrastructure")
                .allowEmptyShould(true);
    }

    private static String domain(String basePackage) {
        return basePackage + ".domain..";
    }

    private static String application(String basePackage) {
        return basePackage + ".application..";
    }

    private static String infrastructure(String basePackage) {
        return basePackage + ".infrastructure..";
    }
}

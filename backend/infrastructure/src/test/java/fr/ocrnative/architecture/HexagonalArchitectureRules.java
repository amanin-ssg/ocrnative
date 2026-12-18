package fr.ocrnative.architecture;

import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Règles de l'architecture hexagonale, paramétrées par le paquet racine
 * pour pouvoir être éprouvées sur des classes volontairement fautives.
 */
final class HexagonalArchitectureRules {

    private HexagonalArchitectureRules() {
    }

    /**
     * Liste blanche : le domaine ne dépend que du JDK et de lui-même.
     * Toute bibliothèque tierce (Spring, Jakarta, Jackson, Lombok…) et toute couche externe sont refusées.
     */
    static ArchRule domainOnlyDependsOnJdkAndItself(String basePackage) {
        return classes()
                .that().resideInAPackage(domain(basePackage))
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", domain(basePackage))
                // Pas d'allowEmptyShould : un domaine vide veut dire qu'il a quitté fr.ocrnative.domain.
                .as("le domaine ne dépend que du JDK et de lui-même");
    }

    static ArchRule applicationDoesNotDependOnInfrastructure(String basePackage) {
        return noClasses()
                .that().resideInAPackage(application(basePackage))
                .should().dependOnClassesThat().resideInAPackage(infrastructure(basePackage))
                .as("l'application ne dépend pas de l'infrastructure")
                // TODO(#6) : retirer allowEmptyShould quand l'application aura ses premiers cas d'usage.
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

package fr.ocrnative.architecture;

import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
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
                // Pas d'allowEmptyShould : une application vide veut dire qu'elle a quitté fr.ocrnative.application.
                .as("l'application ne dépend pas de l'infrastructure");
    }

    /** La bibliothèque PDF (#116) n'est connue que des adaptateurs : l'application passe par ses ports. */
    static ArchRule pdfLibraryStaysInTheInfrastructure(String basePackage) {
        return noClasses()
                .that().resideInAPackage(application(basePackage))
                .should().dependOnClassesThat().resideInAPackage("org.apache.pdfbox..")
                .allowEmptyShould(true)
                .as("PDFBox reste dans l'infrastructure");
    }

    /** Les adaptateurs web n'atteignent l'application que par ses ports entrants (cas d'usage). */
    static ArchRule webAdaptersUseApplicationOnlyThroughInboundPorts(String basePackage) {
        return noClasses()
                .that().resideInAPackage(basePackage + ".infrastructure.web..")
                .should().dependOnClassesThat(resideInAPackage(application(basePackage))
                        .and(not(resideInAPackage(basePackage + ".application.port.in.."))))
                .as("les adaptateurs web n'utilisent l'application que par ses ports entrants");
    }

    /** Les adaptateurs OCR (implémentations du port {@code OcrProvider}) vivent dans l'infrastructure. */
    static ArchRule ocrAdaptersResideInTheInfrastructure(String basePackage) {
        return classes()
                .that().implement(ocrProvider(basePackage))
                .should().resideInAPackage(infrastructure(basePackage))
                // Pas d'allowEmptyShould : sans adaptateur, l'interface aurait quitté application.port.out.
                .as("les adaptateurs OCR sont dans l'infrastructure");
    }

    /**
     * Hors du paquet OCR de l'infrastructure (adaptateurs et leur configuration Spring), on ne connaît que le port :
     * le cas d'usage ne sait pas quel fournisseur lit la carte.
     */
    static ArchRule ocrAdaptersAreKnownOnlyByTheOcrPackage(String basePackage) {
        return classes()
                .that().implement(ocrProvider(basePackage))
                .should().onlyHaveDependentClassesThat().resideInAPackage(basePackage + ".infrastructure.ocr..")
                .as("seul le paquet OCR de l'infrastructure connaît les adaptateurs OCR");
    }

    private static String ocrProvider(String basePackage) {
        return basePackage + ".application.port.out.OcrProvider";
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

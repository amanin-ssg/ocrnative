package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.ocr.CauseEchecOcr;

import java.util.Objects;
import java.util.Optional;

/**
 * Transition du cycle de lecture d'un dossier, sans aucune donnée personnelle : elle peut être journalisée.
 *
 * @param statut nouveau statut du dossier
 * @param essais essais déjà commencés
 * @param cause    cause de l'échec de l'essai, si l'essai a échoué (relancé ou non)
 * @param anomalie adaptateur OCR sorti de son contrat (classe de l'exception levée, ou « réponse vide »),
 *                 jamais le message de l'exception, qui pourrait contenir des valeurs lues
 */
public record TransitionOcr(NumeroDossier numero, StatutDossier statut, int essais, Optional<CauseEchecOcr> cause,
                            Optional<String> anomalie) implements EvenementDeLecture {

    public TransitionOcr {
        Objects.requireNonNull(numero, "numero");
        Objects.requireNonNull(statut, "statut");
        Objects.requireNonNull(cause, "cause");
        Objects.requireNonNull(anomalie, "anomalie");
    }

    public TransitionOcr(NumeroDossier numero, StatutDossier statut, int essais, Optional<CauseEchecOcr> cause) {
        this(numero, statut, essais, cause, Optional.empty());
    }
}

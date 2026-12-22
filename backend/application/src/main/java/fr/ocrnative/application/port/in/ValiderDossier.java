package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.decision.DecisionAgent;
import fr.ocrnative.domain.dossier.NumeroDossier;

/**
 * Cas d'usage : l'agent tranche les écarts, corrige si besoin, et valide le dossier (#134).
 */
public interface ValiderDossier {

    /**
     * Juge la décision (#133) et, si elle est recevable, l'enregistre en une seule transaction : statut VALIDE,
     * instant de validation et valeurs retenues. La saisie, la lecture et la comparaison restent inchangées.
     * Une panne de la base lève une exception.
     */
    ResultatValidationDossier valider(NumeroDossier numero, DecisionAgent decision);
}

package fr.ocrnative.domain.decision;

import fr.ocrnative.domain.saisie.Champ;

import java.util.Map;

/**
 * Décision envoyée par l'agent (#133) : un choix par champ tranché, et l'attestation du contrôle manuel.
 *
 * @param choix choix par champ comparé ; un champ absent retient la saisie s'il est conforme ou si la lecture a
 *              échoué, et manque s'il est en écart
 */
public record DecisionAgent(Map<Champ, Choix> choix, boolean controleManuelAtteste) {
}

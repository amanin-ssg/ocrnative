package fr.ocrnative.domain.decision;

import fr.ocrnative.domain.saisie.Champ;

import java.util.Optional;

/**
 * Valeur retenue par l'agent pour un champ comparé (#133), normalisée comme une saisie (dates en jj/mm/aaaa).
 *
 * @param correctionBrute ce que l'agent a tapé, seulement pour une correction (dates : jour/mois/année)
 */
public record ValeurRetenue(Champ champ, OrigineValeur origine, String valeur, Optional<String> correctionBrute) {
}

package fr.ocrnative.domain.decision;

import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.saisie.Champ;

import java.util.Objects;
import java.util.Optional;

/**
 * Valeur retenue par l'agent pour un champ comparé (#133), normalisée comme une saisie (dates en jj/mm/aaaa).
 *
 * @param correctionBrute ce que l'agent a tapé, présent si et seulement si la valeur est une correction
 *                        (dates : jour/mois/année)
 */
public record ValeurRetenue(Champ champ, OrigineValeur origine, String valeur, Optional<String> correctionBrute) {

    public ValeurRetenue {
        Objects.requireNonNull(champ, "champ");
        Objects.requireNonNull(origine, "origine");
        Objects.requireNonNull(valeur, "valeur");
        Objects.requireNonNull(correctionBrute, "correctionBrute");
        if (!ComparaisonIdentite.CHAMPS_COMPARES.contains(champ)) {
            throw new IllegalArgumentException("Seuls les champs comparés ont une valeur retenue : " + champ);
        }
        if (correctionBrute.isPresent() != (origine == OrigineValeur.CORRECTION)) {
            throw new IllegalArgumentException("Une correction, et elle seule, garde sa saisie brute : " + champ);
        }
    }

    /** Les valeurs sont des données personnelles : elles n'apparaissent pas dans les journaux. */
    @Override
    public String toString() {
        return "ValeurRetenue[" + champ + ", " + origine + "]";
    }
}

package fr.ocrnative.domain.decision;

import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.saisie.Champ;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Décision envoyée par l'agent (#133) : un choix par champ tranché, et l'attestation du contrôle manuel.
 *
 * @param choix choix par champ comparé ; un champ absent retient la saisie s'il est conforme ou si la lecture a
 *              échoué, et manque s'il est en écart. Une date se corrige en jour / mois / année, un texte en texte.
 */
public record DecisionAgent(Map<Champ, Choix> choix, boolean controleManuelAtteste) {

    static final Set<Champ> DATES = Set.of(Champ.DATE_DE_NAISSANCE, Champ.DATE_EXPIRATION);

    public DecisionAgent {
        Objects.requireNonNull(choix, "choix");
        EnumMap<Champ, Choix> copie = new EnumMap<>(Champ.class);
        choix.forEach((champ, choixDuChamp) -> {
            Objects.requireNonNull(champ, "champ");
            Objects.requireNonNull(choixDuChamp, "choix de " + champ);
            if (!ComparaisonIdentite.CHAMPS_COMPARES.contains(champ)) {
                throw new IllegalArgumentException("Seuls les champs comparés se tranchent : " + champ);
            }
            if (choixDuChamp instanceof Choix.Corriger(Correction correction)
                    && DATES.contains(champ) != correction instanceof Correction.Date) {
                throw new IllegalArgumentException("Une date se corrige en jour / mois / année, un texte en texte : "
                        + champ);
            }
            copie.put(champ, choixDuChamp);
        });
        choix = java.util.Collections.unmodifiableMap(copie);
    }
}

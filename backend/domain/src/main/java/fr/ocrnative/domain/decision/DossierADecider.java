package fr.ocrnative.domain.decision;

import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.saisie.Champ;

import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Ce que le domaine doit savoir d'un dossier pour juger la décision de l'agent (#133).
 *
 * @param soumisLe    jour du dépôt : référence des règles de date (précision BO E1)
 * @param saisies     les 6 valeurs saisies, normalisées, dates au format jj/mm/aaaa
 * @param comparaison comparaison figée (#9) d'un dossier lu, OCR_TERMINE ou déjà VALIDE ; vide sinon
 */
public record DossierADecider(NumeroDossier numero, StatutDossier statut, LocalDate soumisLe,
                              Map<Champ, String> saisies, Optional<ComparaisonIdentite> comparaison) {

    public DossierADecider {
        Objects.requireNonNull(numero, "numero");
        Objects.requireNonNull(statut, "statut");
        Objects.requireNonNull(soumisLe, "soumisLe");
        Objects.requireNonNull(saisies, "saisies");
        Objects.requireNonNull(comparaison, "comparaison");
        if (!saisies.keySet().equals(java.util.Set.copyOf(ComparaisonIdentite.CHAMPS_COMPARES))) {
            throw new IllegalArgumentException("Les saisies portent sur les 6 champs comparés : " + saisies.keySet());
        }
        saisies.values().forEach(valeur -> Objects.requireNonNull(valeur, "saisie"));
        if (comparaison.isPresent() && statut != StatutDossier.OCR_TERMINE && statut != StatutDossier.VALIDE) {
            throw new IllegalArgumentException("Seul un dossier lu a une comparaison : " + numero + " " + statut);
        }
        saisies = Collections.unmodifiableMap(new EnumMap<>(saisies));
    }

    /** Les valeurs saisies sont des données personnelles : elles n'apparaissent pas dans les journaux. */
    @Override
    public String toString() {
        return "DossierADecider[" + numero + ", " + statut + ", déposé le " + soumisLe + "]";
    }
}

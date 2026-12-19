package fr.ocrnative.domain.dossier;

import java.util.Objects;

/**
 * Référence opaque d'un fichier stocké, rendue par l'adaptateur de stockage.
 */
public record ReferenceStockage(String valeur) {

    public ReferenceStockage {
        Objects.requireNonNull(valeur, "valeur");
        if (valeur.isBlank()) {
            throw new IllegalArgumentException("Référence de stockage vide");
        }
    }
}

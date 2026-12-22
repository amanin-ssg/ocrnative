package fr.ocrnative.application.port.out;

import fr.ocrnative.domain.dossier.ReferenceStockage;
import fr.ocrnative.domain.dossier.TypeDocument;

/** Type et emplacement de la pièce d'un dossier, lus pour l'afficher (#116). */
public record PieceStockee(TypeDocument type, ReferenceStockage reference) {

    public PieceStockee {
        java.util.Objects.requireNonNull(type, "type");
        java.util.Objects.requireNonNull(reference, "reference");
    }
}

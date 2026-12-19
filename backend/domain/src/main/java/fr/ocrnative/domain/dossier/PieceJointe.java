package fr.ocrnative.domain.dossier;

import java.util.Objects;

/**
 * Recto de la CNI joint au dossier : type détecté, taille, nombre de pages, empreinte et référence de stockage.
 */
public record PieceJointe(TypeDocument type, long taille, int nombreDePages, Empreinte empreinte, ReferenceStockage reference) {

    public PieceJointe {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(empreinte, "empreinte");
        Objects.requireNonNull(reference, "reference");
        // Contrôlé ici aussi parce que l'adaptateur de persistance reconstitue la pièce sans passer par PieceVerifiee.
        if (taille <= 0) {
            throw new IllegalArgumentException("Taille d'une pièce jointe attendue positive : " + taille);
        }
        if (nombreDePages < 1) {
            throw new IllegalArgumentException("Une pièce jointe a au moins une page : " + nombreDePages);
        }
    }
}

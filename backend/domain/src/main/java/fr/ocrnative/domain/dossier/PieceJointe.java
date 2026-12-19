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
    }
}

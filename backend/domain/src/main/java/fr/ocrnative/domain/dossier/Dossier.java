package fr.ocrnative.domain.dossier;

import fr.ocrnative.domain.identite.IdentiteDeclaree;

import java.time.LocalDate;

/**
 * Agrégat dossier : identité déclarée (brute et normalisée), recto de la CNI, statut et date de soumission.
 */
public record Dossier(
        IdentifiantDossier id,
        NumeroDossier numero,
        StatutDossier statut,
        LocalDate soumisLe,
        IdentiteDeclaree identite,
        PieceJointe piece) {

    public static Dossier soumettre(IdentifiantDossier id, NumeroDossier numero, LocalDate soumisLe,
                                    IdentiteDeclaree identite, PieceJointe piece) {
        throw new UnsupportedOperationException("à implémenter");
    }
}

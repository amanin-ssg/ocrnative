package fr.ocrnative.domain.dossier;

import fr.ocrnative.domain.identite.IdentiteDeclaree;

import java.time.LocalDate;
import java.util.Objects;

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

    public Dossier {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(numero, "numero");
        Objects.requireNonNull(statut, "statut");
        Objects.requireNonNull(soumisLe, "soumisLe");
        Objects.requireNonNull(identite, "identite");
        Objects.requireNonNull(piece, "piece");
        if (numero.annee() != soumisLe.getYear()) {
            throw new IllegalArgumentException("Le numéro " + numero + " ne porte pas l'année de soumission " + soumisLe);
        }
    }

    public static Dossier soumettre(IdentifiantDossier id, NumeroDossier numero, LocalDate soumisLe,
                                    IdentiteDeclaree identite, PieceJointe piece) {
        return new Dossier(id, numero, StatutDossier.SOUMIS, soumisLe, identite, piece);
    }
}

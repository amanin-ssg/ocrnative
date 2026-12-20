package fr.ocrnative.domain.dossier;

import fr.ocrnative.domain.identite.IdentiteDeclaree;
import fr.ocrnative.domain.ocr.LectureOcr;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Agrégat dossier : identité déclarée (brute et normalisée), recto de la CNI, date de soumission
 * et suivi de la lecture automatique.
 */
public record Dossier(
        IdentifiantDossier id,
        NumeroDossier numero,
        LocalDate soumisLe,
        IdentiteDeclaree identite,
        PieceJointe piece,
        SuiviOcr ocr) {

    public Dossier {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(numero, "numero");
        Objects.requireNonNull(soumisLe, "soumisLe");
        Objects.requireNonNull(identite, "identite");
        Objects.requireNonNull(piece, "piece");
        Objects.requireNonNull(ocr, "ocr");
        if (numero.annee() != soumisLe.getYear()) {
            throw new IllegalArgumentException("Le numéro " + numero + " ne porte pas l'année de soumission " + soumisLe);
        }
    }

    public static Dossier soumettre(IdentifiantDossier id, NumeroDossier numero, Instant depot,
                                    IdentiteDeclaree identite, PieceJointe piece) {
        throw new UnsupportedOperationException("#80");
    }

    public StatutDossier statut() {
        return ocr.statut();
    }

    public Dossier commencerLecture(Instant maintenant) {
        throw new UnsupportedOperationException("#80");
    }

    public Dossier enregistrerLecture(LectureOcr lecture, Instant maintenant, ReglesDeLecture regles) {
        throw new UnsupportedOperationException("#80");
    }

    public Dossier abandonner(Instant maintenant, ReglesDeLecture regles) {
        throw new UnsupportedOperationException("#80");
    }
}

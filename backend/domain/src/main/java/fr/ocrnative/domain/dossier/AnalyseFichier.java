package fr.ocrnative.domain.dossier;

import java.util.Objects;
import java.util.Optional;

/**
 * Ce que l'analyse du contenu révèle d'un fichier : type réel (vide s'il n'est ni JPEG, ni PNG, ni PDF),
 * lisibilité et nombre de pages. L'analyse elle-même (PDFBox, décodage d'image) reste dans l'infrastructure.
 */
public record AnalyseFichier(Optional<TypeDocument> type, boolean lisible, int nombreDePages) {

    public AnalyseFichier {
        Objects.requireNonNull(type, "type");
        if (nombreDePages < 0) {
            throw new IllegalArgumentException("Nombre de pages négatif : " + nombreDePages);
        }
    }
}

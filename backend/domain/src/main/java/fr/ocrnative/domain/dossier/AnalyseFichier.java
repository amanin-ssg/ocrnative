package fr.ocrnative.domain.dossier;

/**
 * Résultat de l'analyse complète d'un fichier : lisibilité et nombre de pages (1 pour une image).
 */
public record AnalyseFichier(boolean lisible, int nombreDePages) {

    public AnalyseFichier {
        if (nombreDePages < 0) {
            throw new IllegalArgumentException("Nombre de pages négatif : " + nombreDePages);
        }
    }
}

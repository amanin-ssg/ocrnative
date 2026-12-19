package fr.ocrnative.domain.identite;

/**
 * Identité telle que saisie par l'usager, valeurs brutes non vérifiées.
 * Le nom d'usage est facultatif : null ou vide.
 */
public record SaisieIdentite(
        String nomDeNaissance,
        String nomDUsage,
        String prenoms,
        SaisieDate dateDeNaissance,
        String lieuDeNaissance,
        String numeroDocument,
        SaisieDate dateExpiration) {
}

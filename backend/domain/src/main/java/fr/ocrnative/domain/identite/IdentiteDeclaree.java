package fr.ocrnative.domain.identite;

import fr.ocrnative.domain.Horloge;

import java.util.Optional;

/**
 * Identité déclarée par l'usager, conforme aux règles de saisie partagées avec le front.
 */
public record IdentiteDeclaree(
        NomDeNaissance nomDeNaissance,
        Optional<NomDUsage> nomDUsage,
        Prenoms prenoms,
        DateDeNaissance dateDeNaissance,
        LieuDeNaissance lieuDeNaissance,
        NumeroDocument numeroDocument,
        DateExpiration dateExpiration) {

    public static ResultatValidation valider(SaisieIdentite saisie, Horloge horloge) {
        throw new UnsupportedOperationException("à implémenter");
    }
}

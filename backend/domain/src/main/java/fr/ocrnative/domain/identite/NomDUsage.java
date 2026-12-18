package fr.ocrnative.domain.identite;

import java.util.Optional;

/**
 * Nom d'usage, facultatif : mêmes règles que le nom de naissance quand il est renseigné.
 */
public final class NomDUsage extends ValeurSaisie<String, String> {

    private NomDUsage(String brute, String valeur) {
        super(brute, valeur);
    }

    static Verification<Optional<NomDUsage>> depuis(String brute) {
        if (Texte.normaliser(brute).isEmpty()) {
            return Verification.conforme(Optional.empty());
        }
        return Texte.verifier(brute, Texte.NOM)
                .puis(valeur -> Verification.conforme(Optional.of(new NomDUsage(brute, valeur))));
    }
}

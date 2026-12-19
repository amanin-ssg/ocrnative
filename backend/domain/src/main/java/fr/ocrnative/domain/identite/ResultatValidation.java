package fr.ocrnative.domain.identite;

import fr.ocrnative.domain.saisie.ErreurDeSaisie;

import java.util.List;
import java.util.Objects;

/**
 * Résultat de la validation d'une saisie : soit l'identité, soit la liste complète des erreurs.
 */
public sealed interface ResultatValidation {

    record Valide(IdentiteDeclaree identite) implements ResultatValidation {
        public Valide {
            Objects.requireNonNull(identite, "identite");
        }
    }

    record Invalide(List<ErreurDeSaisie> erreurs) implements ResultatValidation {
        public Invalide {
            erreurs = List.copyOf(erreurs);
            if (erreurs.isEmpty()) {
                throw new IllegalArgumentException("Une saisie invalide a au moins une erreur");
            }
        }
    }
}

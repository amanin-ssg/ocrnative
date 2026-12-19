package fr.ocrnative.domain.saisie;

import java.util.Objects;

/**
 * Une erreur de saisie : le champ fautif et la première règle qu'il ne respecte pas.
 */
public record ErreurDeSaisie(Champ champ, CodeErreur code) {

    public ErreurDeSaisie {
        Objects.requireNonNull(champ, "champ");
        Objects.requireNonNull(code, "code");
    }
}

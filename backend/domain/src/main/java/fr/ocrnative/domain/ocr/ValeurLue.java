package fr.ocrnative.domain.ocr;

import java.util.Objects;

/**
 * Ce que la lecture automatique a obtenu pour un champ de la carte.
 */
public sealed interface ValeurLue {

    static ValeurLue lue(String texte) {
        return new Lue(texte);
    }

    static ValeurLue absente() {
        return new Absente();
    }

    static ValeurLue illisible() {
        return new Illisible();
    }

    /** Texte brut, tel que lu sur la carte, sans conversion ni normalisation (qui relèvent de #9). */
    record Lue(String texte) implements ValeurLue {
        public Lue {
            Objects.requireNonNull(texte, "texte");
            if (texte.isBlank()) {
                throw new IllegalArgumentException("Un texte lu vide est une valeur Absente");
            }
        }
    }

    /** Le champ n'a pas été trouvé sur la carte. */
    record Absente() implements ValeurLue {
    }

    /** Le champ a été trouvé mais pas déchiffré. */
    record Illisible() implements ValeurLue {
    }
}

package fr.ocrnative.domain.ocr;

import java.util.Objects;
import java.util.regex.Pattern;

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

    /**
     * Texte brut, tel que lu sur la carte, sans conversion ni normalisation (qui relèvent de #9).
     * Un texte vide, ou fait seulement d'espaces, est une valeur {@link Absente}.
     */
    record Lue(String texte) implements ValeurLue {

        /**
         * Espaces au sens Unicode (White_Space : comprend U+00A0 et U+202F, que {@link String#isBlank()} ignore),
         * comme la normalisation de la saisie, plus U+FEFF (BOM) qu'un OCR ou un PDF peut laisser seul.
         */
        private static final Pattern RIEN_QUE_DES_ESPACES =
                Pattern.compile("[\\s\\x{FEFF}]*", Pattern.UNICODE_CHARACTER_CLASS);

        public Lue {
            Objects.requireNonNull(texte, "texte");
            if (RIEN_QUE_DES_ESPACES.matcher(texte).matches()) {
                throw new IllegalArgumentException("Un texte lu vide est une valeur Absente");
            }
        }

        /** Le texte lu est une donnée personnelle : il n'apparaît pas dans les journaux ni les messages. */
        @Override
        public String toString() {
            return "Lue[texte masqué, " + texte.length() + " caractères]";
        }
    }

    /** Le champ n'a pas été trouvé sur la carte. */
    record Absente() implements ValeurLue {
    }

    /** Le champ a été trouvé mais pas déchiffré. */
    record Illisible() implements ValeurLue {
    }
}

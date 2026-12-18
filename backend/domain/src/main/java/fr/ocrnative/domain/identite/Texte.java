package fr.ocrnative.domain.identite;

import java.util.regex.Pattern;

import static fr.ocrnative.domain.identite.CodeErreur.CARACTERES_INTERDITS;
import static fr.ocrnative.domain.identite.CodeErreur.OBLIGATOIRE;
import static fr.ocrnative.domain.identite.CodeErreur.TROP_LONG;

/**
 * Règles communes des champs texte (US-5.2), dans l'ordre : obligatoire, caractères, longueur.
 */
final class Texte {

    static final int LONGUEUR_MAXIMALE = 100;

    /** Lettres (accentuées comprises), espace, trait d'union, apostrophes droite et typographique. */
    static final Pattern NOM = Pattern.compile("[\\p{L} '’-]+");
    /** Comme le nom, plus la virgule qui sépare les prénoms sur la carte. */
    static final Pattern PRENOMS = Pattern.compile("[\\p{L} ,'’-]+");
    /** Comme le nom, plus les chiffres ASCII et les parenthèses : « Paris 15e (75) ». */
    static final Pattern LIEU = Pattern.compile("[\\p{L}0-9 ()'’-]+");

    private static final Pattern ESPACES = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    private Texte() {
    }

    /** Espaces de début et de fin retirés, espaces multiples réduits à un seul. */
    static String normaliser(String brute) {
        return brute == null ? "" : ESPACES.matcher(brute).replaceAll(" ").strip();
    }

    static Verification<String> verifier(String brute, Pattern caracteresPermis) {
        String valeur = normaliser(brute);
        if (valeur.isEmpty()) {
            return Verification.nonConforme(OBLIGATOIRE);
        }
        if (!caracteresPermis.matcher(valeur).matches()) {
            return Verification.nonConforme(CARACTERES_INTERDITS);
        }
        if (valeur.length() > LONGUEUR_MAXIMALE) {
            return Verification.nonConforme(TROP_LONG);
        }
        return Verification.conforme(valeur);
    }
}

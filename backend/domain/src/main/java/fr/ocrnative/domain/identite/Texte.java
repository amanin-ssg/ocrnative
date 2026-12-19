package fr.ocrnative.domain.identite;

import java.text.Normalizer;
import java.util.regex.Pattern;

import static fr.ocrnative.domain.identite.CodeErreur.CARACTERES_INTERDITS;
import static fr.ocrnative.domain.identite.CodeErreur.OBLIGATOIRE;
import static fr.ocrnative.domain.identite.CodeErreur.TROP_LONG;

/**
 * Règles communes des champs texte (US-5.2), dans l'ordre : obligatoire, caractères, longueur.
 */
final class Texte {

    static final int LONGUEUR_MAXIMALE = 100;

    /**
     * Lettres latines que peut imprimer la CNI (#49) : ASCII, Latin-1 sans × ni ÷, Latin étendu A (é, ç, œ, ñ, Ł, ő, č…).
     * Classe explicite, identique côté front, plutôt que \\p{IsLatin} qui accepte aussi la pleine chasse,
     * les ligatures, les chiffres romains ou les petites capitales, et dépend de la version d'Unicode.
     */
    static final String LETTRE = "A-Za-z\\u00C0-\\u00D6\\u00D8-\\u00F6\\u00F8-\\u017F";

    /**
     * Lettres de l'alphabet latin (accentuées comprises : é, ç, œ, ñ…), espace, trait d'union, apostrophes droite et typographique,
     * avec au moins une lettre : « - » ou « ' » seuls sont refusés. La CNI n'imprime que l'alphabet latin (#49).
     */
    static final Pattern NOM = Pattern.compile("(?=.*[" + LETTRE + "])[" + LETTRE + " '’-]+");
    /** Comme le nom, plus la virgule qui sépare les prénoms sur la carte. */
    static final Pattern PRENOMS = Pattern.compile("(?=.*[" + LETTRE + "])[" + LETTRE + " ,'’-]+");
    /** Comme le nom, plus les chiffres ASCII et les parenthèses : « Paris 15e (75) ». */
    static final Pattern LIEU = Pattern.compile("(?=.*[" + LETTRE + "])[" + LETTRE + "0-9 ()'’-]+");

    private static final Pattern ESPACES = Pattern.compile("\\s+", Pattern.UNICODE_CHARACTER_CLASS);

    private Texte() {
    }

    /**
     * Composition Unicode NFC (un « e » suivi d'un accent combinant devient « é »),
     * puis espaces de début et de fin retirés et espaces multiples réduits à un seul.
     */
    static String normaliser(String brute) {
        if (brute == null) {
            return "";
        }
        String compose = Normalizer.normalize(brute, Normalizer.Form.NFC);
        return ESPACES.matcher(compose).replaceAll(" ").strip();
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

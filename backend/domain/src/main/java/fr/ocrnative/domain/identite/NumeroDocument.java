package fr.ocrnative.domain.identite;

import java.util.Locale;
import java.util.regex.Pattern;

import static fr.ocrnative.domain.identite.CodeErreur.FORMAT_NUMERO_DOCUMENT;
import static fr.ocrnative.domain.identite.CodeErreur.OBLIGATOIRE;

/**
 * Numéro de la CNI : normalisé en majuscules sans espace, puis 9 lettres ou chiffres ASCII.
 */
public final class NumeroDocument extends ValeurSaisie<String, String> {

    private static final Pattern FORMAT = Pattern.compile("[A-Z0-9]{9}");
    private static final Pattern ESPACES = Pattern.compile("\\s", Pattern.UNICODE_CHARACTER_CLASS);

    private NumeroDocument(String brute, String valeur) {
        super(brute, valeur);
    }

    static Verification<NumeroDocument> depuis(String brute) {
        String valeur = brute == null ? "" : ESPACES.matcher(brute).replaceAll("").toUpperCase(Locale.ROOT);
        if (valeur.isEmpty()) {
            return Verification.nonConforme(OBLIGATOIRE);
        }
        if (!FORMAT.matcher(valeur).matches()) {
            return Verification.nonConforme(FORMAT_NUMERO_DOCUMENT);
        }
        return Verification.conforme(new NumeroDocument(brute, valeur));
    }
}

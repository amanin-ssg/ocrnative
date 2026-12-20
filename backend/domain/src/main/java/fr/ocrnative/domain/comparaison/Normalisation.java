package fr.ocrnative.domain.comparaison;

import java.text.Normalizer;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Normalisation de comparaison (#92), appliquée des deux côtés : saisie de l'usager et texte brut lu par l'OCR.
 * Le trait d'union et les parenthèses restent significatifs ; aucune confusion O/0 ou I/1 n'est corrigée
 * (un tel écart est à trancher par l'agent).
 */
public final class Normalisation {

    private static final Pattern MARQUES_COMBINANTES = Pattern.compile("\\p{M}+");
    /**
     * Espaces au sens Unicode (White_Space) : espace insécable, espace fine, tabulation…, plus U+FEFF (BOM),
     * comme {@link fr.ocrnative.domain.ocr.ValeurLue}.
     */
    private static final Pattern ESPACES = Pattern.compile("[\\s\\x{FEFF}]+", Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern DATE_COLLEE = Pattern.compile("(\\d{2})(\\d{2})(\\d{4})");
    /** Le second séparateur est le même que le premier (référence arrière), à une espace près autour. */
    private static final Pattern DATE_SEPAREE =
            Pattern.compile("(\\d{1,2}) ?([./ -]) ?(\\d{1,2}) ?\\2 ?(\\d{4})");

    private Normalisation() {
    }

    /**
     * Nom de naissance, prénoms et lieu de naissance, dans l'ordre : décomposition puis retrait des accents,
     * ligatures développées, majuscules, apostrophe droite, virgule comptée comme un espace, tout espace Unicode
     * compté comme un espace, espaces réduits et retirés aux extrémités.
     */
    public static String texte(String valeur) {
        Objects.requireNonNull(valeur, "valeur");
        String sansAccents = MARQUES_COMBINANTES
                .matcher(Normalizer.normalize(valeur, Normalizer.Form.NFD))
                .replaceAll("");
        String sansLigatures = sansAccents.replace("Œ", "OE").replace("œ", "oe").replace("Æ", "AE").replace("æ", "ae");
        String majuscules = sansLigatures.toUpperCase(Locale.ROOT).replace('’', '\'').replace(',', ' ');
        return espacesReduits(majuscules);
    }

    /**
     * Numéro du document : majuscules, sans aucun espace. Le numéro saisi est en ASCII (A-Z, 0-9, contrôlé par #40) ;
     * un caractère hors ASCII lu par l'OCR reste tel quel et donne un écart.
     */
    public static String numeroDocument(String valeur) {
        Objects.requireNonNull(valeur, "valeur");
        return ESPACES.matcher(valeur.toUpperCase(Locale.ROOT)).replaceAll("");
    }

    /**
     * Date lue au format jour, mois, année sur 4 chiffres, séparés par une espace, un point, une barre oblique
     * ou un tiret (le même deux fois), ou collés (8 chiffres) ; vide si le texte ne donne pas une date existante.
     */
    public static Optional<LocalDate> date(String lue) {
        Objects.requireNonNull(lue, "lue");
        String texte = espacesReduits(lue);
        Matcher collee = DATE_COLLEE.matcher(texte);
        if (collee.matches()) {
            return dateExistante(collee.group(1), collee.group(2), collee.group(3));
        }
        Matcher separee = DATE_SEPAREE.matcher(texte);
        if (separee.matches()) {
            return dateExistante(separee.group(1), separee.group(3), separee.group(4));
        }
        return Optional.empty();
    }

    private static Optional<LocalDate> dateExistante(String jour, String mois, String annee) {
        try {
            return Optional.of(LocalDate.of(Integer.parseInt(annee), Integer.parseInt(mois), Integer.parseInt(jour)));
        } catch (DateTimeException dateInexistante) {
            return Optional.empty();
        }
    }

    public static ResultatComparaison comparerTextes(String saisie, String lue) {
        return texte(saisie).equals(texte(lue)) ? ResultatComparaison.EGALES : ResultatComparaison.DIFFERENTES;
    }

    public static ResultatComparaison comparerNumeros(String saisi, String lu) {
        return numeroDocument(saisi).equals(numeroDocument(lu)) ? ResultatComparaison.EGALES : ResultatComparaison.DIFFERENTES;
    }

    public static ResultatComparaison comparerDates(LocalDate saisie, String lue) {
        Objects.requireNonNull(saisie, "saisie");
        return date(lue)
                .map(lu -> lu.equals(saisie) ? ResultatComparaison.EGALES : ResultatComparaison.DIFFERENTES)
                .orElse(ResultatComparaison.NON_INTERPRETABLE);
    }

    private static String espacesReduits(String valeur) {
        return ESPACES.matcher(valeur).replaceAll(" ").strip();
    }
}

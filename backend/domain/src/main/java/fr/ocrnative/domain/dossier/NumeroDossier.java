package fr.ocrnative.domain.dossier;

import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Numéro du dossier montré à l'usager : OCR-AAAA-NNNNNN, compteur annuel sur 6 chiffres (000001 à 999999).
 */
public record NumeroDossier(int annee, int sequence) {

    private static final int SEQUENCE_MAXIMALE = 999_999;

    /** Forme écrite exacte, chiffres ASCII seulement. */
    private static final Pattern FORMAT = Pattern.compile("OCR-([0-9]{4})-([0-9]{6})");

    public NumeroDossier {
        if (annee < 1000 || annee > 9999) {
            throw new IllegalArgumentException("Année sur 4 chiffres attendue : " + annee);
        }
        if (sequence < 1 || sequence > SEQUENCE_MAXIMALE) {
            throw new IllegalArgumentException("Compteur attendu entre 1 et " + SEQUENCE_MAXIMALE + " : " + sequence);
        }
    }

    public static NumeroDossier premier(int annee) {
        return new NumeroDossier(annee, 1);
    }

    /** Relit un numéro écrit par {@link #valeur()}, ou rien si le texte n'est pas exactement un numéro valide. */
    public static Optional<NumeroDossier> lire(String texte) {
        Matcher numero = FORMAT.matcher(Objects.requireNonNull(texte, "texte"));
        if (!numero.matches()) {
            return Optional.empty();
        }
        int annee = Integer.parseInt(numero.group(1));
        int sequence = Integer.parseInt(numero.group(2));
        if (annee < 1000 || sequence < 1) {
            return Optional.empty();
        }
        return Optional.of(new NumeroDossier(annee, sequence));
    }

    public NumeroDossier suivant() {
        return new NumeroDossier(annee, sequence + 1);
    }

    public String valeur() {
        return "OCR-%04d-%06d".formatted(annee, sequence);
    }

    @Override
    public String toString() {
        return valeur();
    }
}

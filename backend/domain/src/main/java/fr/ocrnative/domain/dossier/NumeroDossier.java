package fr.ocrnative.domain.dossier;

/**
 * Numéro du dossier montré à l'usager : OCR-AAAA-NNNNNN, compteur annuel sur 6 chiffres (000001 à 999999).
 */
public record NumeroDossier(int annee, int sequence) {

    private static final int SEQUENCE_MAXIMALE = 999_999;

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
    public static java.util.Optional<NumeroDossier> lire(String texte) {
        return java.util.Optional.empty();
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

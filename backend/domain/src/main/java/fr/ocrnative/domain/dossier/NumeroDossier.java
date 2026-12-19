package fr.ocrnative.domain.dossier;

/**
 * Numéro du dossier montré à l'usager : OCR-AAAA-NNNNNN, compteur annuel sur 6 chiffres.
 */
public record NumeroDossier(int annee, int sequence) {

    public static NumeroDossier premier(int annee) {
        throw new UnsupportedOperationException("à implémenter");
    }

    public NumeroDossier suivant() {
        throw new UnsupportedOperationException("à implémenter");
    }

    public String valeur() {
        throw new UnsupportedOperationException("à implémenter");
    }
}

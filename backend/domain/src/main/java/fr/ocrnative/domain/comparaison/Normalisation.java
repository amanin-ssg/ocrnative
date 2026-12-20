package fr.ocrnative.domain.comparaison;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Normalisation de comparaison (#92), appliquée des deux côtés : saisie de l'usager et texte brut lu par l'OCR.
 */
public final class Normalisation {

    private Normalisation() {
    }

    /** Nom de naissance, prénoms et lieu de naissance. */
    public static String texte(String valeur) {
        throw new UnsupportedOperationException("#92");
    }

    /** Numéro du document : majuscules, sans aucun espace. */
    public static String numeroDocument(String valeur) {
        throw new UnsupportedOperationException("#92");
    }

    /**
     * Date lue au format jour, mois, année sur 4 chiffres, séparés par une espace, un point, une barre oblique
     * ou un tiret, ou collés ; vide si le texte ne donne pas une date existante.
     */
    public static Optional<LocalDate> date(String lue) {
        throw new UnsupportedOperationException("#92");
    }

    public static ResultatComparaison comparerTextes(String saisie, String lue) {
        throw new UnsupportedOperationException("#92");
    }

    public static ResultatComparaison comparerNumeros(String saisi, String lu) {
        throw new UnsupportedOperationException("#92");
    }

    public static ResultatComparaison comparerDates(LocalDate saisie, String lue) {
        throw new UnsupportedOperationException("#92");
    }
}

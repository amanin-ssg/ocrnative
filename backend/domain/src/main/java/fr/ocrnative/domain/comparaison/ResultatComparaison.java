package fr.ocrnative.domain.comparaison;

/** Issue de la comparaison d'une valeur saisie et d'une valeur lue, après normalisation des deux côtés. */
public enum ResultatComparaison {
    EGALES,
    DIFFERENTES,
    /** Le texte lu ne donne pas une valeur du type attendu (une date qui n'existe pas, par exemple). */
    NON_INTERPRETABLE
}

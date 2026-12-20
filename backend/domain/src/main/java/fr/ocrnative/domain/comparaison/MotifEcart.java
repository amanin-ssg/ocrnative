package fr.ocrnative.domain.comparaison;

/** Raison d'un champ {@link Verdict#EN_ERREUR} (#93). */
public enum MotifEcart {
    /** Les valeurs diffèrent après normalisation (#92). */
    VALEURS_DIFFERENTES,
    /** Le champ n'a pas été trouvé sur la carte. */
    NON_LU_ABSENT,
    /** Le champ a été trouvé mais pas déchiffré. */
    NON_LU_ILLISIBLE,
    /** Le texte lu ne donne pas une date existante. */
    DATE_NON_INTERPRETABLE
}

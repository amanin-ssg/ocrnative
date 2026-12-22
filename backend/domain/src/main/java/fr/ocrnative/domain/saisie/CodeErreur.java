package fr.ocrnative.domain.saisie;

/**
 * Codes d'erreur de saisie, identiques à ceux du front (US-5.2, US-5.3, US-6.1), et de la décision de l'agent (US-12.1).
 */
public enum CodeErreur {
    OBLIGATOIRE,
    CARACTERES_INTERDITS,
    TROP_LONG,
    FORMAT_NUMERO_DOCUMENT,
    DATE_MAL_FORMEE,
    DATE_INEXISTANTE,
    DATE_NAISSANCE_FUTURE,
    AGE_MAXIMAL_DEPASSE,
    DOCUMENT_EXPIRE,
    EXPIRATION_TROP_LOINTAINE,
    EXPIRATION_AVANT_NAISSANCE,
    FICHIER_OBLIGATOIRE,
    FORMAT_NON_ACCEPTE,
    FICHIER_TROP_LOURD,
    FICHIER_ILLISIBLE,
    PDF_PLUSIEURS_PAGES,
    /** Décision de l'agent (#133) : un écart n'a pas été tranché. */
    CHOIX_OBLIGATOIRE,
    /** Décision de l'agent (#144) : une lecture ou une correction est envoyée pour un champ conforme. */
    CHOIX_INATTENDU,
    /** Décision de l'agent : la lecture est retenue pour un champ qui n'a pas été lu. */
    LECTURE_INDISPONIBLE,
    /** Décision de l'agent : après un échec de lecture, le contrôle sur le document n'est pas attesté. */
    CONTROLE_MANUEL_OBLIGATOIRE,
    /** Décision de l'agent : le dossier n'est pas encore lu et comparé, ni en échec de lecture. */
    DOSSIER_NON_VALIDABLE,
    /** Décision de l'agent : le dossier est déjà validé, ce qui est définitif. */
    DOSSIER_DEJA_VALIDE
}

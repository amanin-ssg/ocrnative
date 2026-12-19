package fr.ocrnative.domain.identite;

/**
 * Codes d'erreur de saisie, identiques à ceux du front (US-5.2, US-5.3).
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
    EXPIRATION_AVANT_NAISSANCE
}

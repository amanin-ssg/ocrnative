/** Codes d'erreur de saisie, identiques à ceux du domaine backend (US-5.5). */
export type CodeErreur =
  | "OBLIGATOIRE"
  | "CARACTERES_INTERDITS"
  | "TROP_LONG"
  | "FORMAT_NUMERO_DOCUMENT"
  | "DATE_MAL_FORMEE"
  | "DATE_INEXISTANTE"
  | "DATE_NAISSANCE_FUTURE"
  | "AGE_MAXIMAL_DEPASSE"
  | "DOCUMENT_EXPIRE"
  | "EXPIRATION_TROP_LOINTAINE"
  | "EXPIRATION_AVANT_NAISSANCE";

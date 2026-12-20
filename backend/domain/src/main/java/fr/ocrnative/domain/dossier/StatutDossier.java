package fr.ocrnative.domain.dossier;

/** Cycle de lecture automatique : SOUMIS → OCR_EN_COURS → OCR_TERMINE ou OCR_ECHEC (relance : retour à SOUMIS). */
public enum StatutDossier {
    SOUMIS,
    OCR_EN_COURS,
    OCR_TERMINE,
    OCR_ECHEC
}

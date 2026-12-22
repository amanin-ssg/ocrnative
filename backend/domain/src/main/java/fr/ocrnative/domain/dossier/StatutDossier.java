package fr.ocrnative.domain.dossier;

/**
 * Cycle d'un dossier : lecture automatique SOUMIS → OCR_EN_COURS → OCR_TERMINE ou OCR_ECHEC (relance : retour à
 * SOUMIS), puis VALIDE quand l'agent a pris sa décision (#133). VALIDE est définitif.
 */
public enum StatutDossier {
    SOUMIS,
    OCR_EN_COURS,
    OCR_TERMINE,
    OCR_ECHEC,
    VALIDE
}

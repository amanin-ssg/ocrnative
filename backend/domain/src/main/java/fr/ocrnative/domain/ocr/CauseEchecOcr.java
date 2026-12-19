package fr.ocrnative.domain.ocr;

/**
 * Raison pour laquelle une lecture automatique n'a pas abouti.
 */
public enum CauseEchecOcr {
    /** Le document n'est pas une CNI nouveau format : relancer donnerait le même résultat. */
    DOCUMENT_NON_RECONNU,
    /** Le fournisseur ne répond pas ou refuse la demande pour l'instant. */
    FOURNISSEUR_INDISPONIBLE,
    /** Le fournisseur n'a pas répondu à temps. */
    DELAI_DEPASSE;

    /** Vrai si une nouvelle tentative peut réussir (les relances relèvent de #8). */
    public boolean relancable() {
        return false;
    }
}

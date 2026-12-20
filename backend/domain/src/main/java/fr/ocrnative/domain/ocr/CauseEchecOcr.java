package fr.ocrnative.domain.ocr;

/**
 * Raison pour laquelle une lecture automatique n'a pas abouti.
 */
public enum CauseEchecOcr {
    /** Le document n'est pas une CNI nouveau format : relancer donnerait le même résultat. */
    DOCUMENT_NON_RECONNU(false),
    /** Le fournisseur ne répond pas ou refuse la demande pour l'instant. */
    FOURNISSEUR_INDISPONIBLE(true),
    /** Le fournisseur n'a pas répondu à temps. */
    DELAI_DEPASSE(true),
    /**
     * Le fichier de la pièce a disparu du disque ou ne peut plus être lu : le fournisseur n'est pas appelé.
     * Cause posée par le traitement (#8), jamais par un fournisseur.
     */
    PIECE_INTROUVABLE(false);

    private final boolean relancable;

    CauseEchecOcr(boolean relancable) {
        this.relancable = relancable;
    }

    /** Vrai si une nouvelle tentative peut réussir (les relances relèvent de #8). */
    public boolean relancable() {
        return relancable;
    }
}

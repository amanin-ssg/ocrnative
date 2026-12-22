package fr.ocrnative.domain.decision;

/** D'où vient la valeur retenue par l'agent pour un champ (#133). */
public enum OrigineValeur {
    /** La valeur saisie par l'usager. */
    SAISIE,
    /** Le texte lu sur la carte, normalisé comme une saisie. */
    LECTURE,
    /** Une valeur saisie par l'agent. */
    CORRECTION
}

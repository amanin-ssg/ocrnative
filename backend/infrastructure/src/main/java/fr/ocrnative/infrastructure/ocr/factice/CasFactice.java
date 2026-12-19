package fr.ocrnative.infrastructure.ocr.factice;

import java.util.Locale;

/**
 * Les lectures préparées du faux fournisseur, une fixture JSON chacune dans {@code ocr-factice/}.
 */
public enum CasFactice {
    CONFORME,
    ECARTS,
    ECHEC,
    INDISPONIBLE;

    /** Nom de la fixture, par exemple {@code ecarts.json}. */
    public String fichier() {
        return nom() + ".json";
    }

    /** Nom employé dans la configuration et la table des empreintes, par exemple {@code ecarts}. */
    public String nom() {
        return name().toLowerCase(Locale.ROOT);
    }
}

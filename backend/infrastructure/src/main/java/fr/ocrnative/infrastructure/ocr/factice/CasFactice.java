package fr.ocrnative.infrastructure.ocr.factice;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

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

    /** Le cas dont le nom de configuration est donné ({@code ecarts}), vide s'il n'existe pas. */
    public static Optional<CasFactice> depuisNom(String nom) {
        return Arrays.stream(values()).filter(cas -> cas.nom().equals(nom)).findFirst();
    }

    /** Les noms possibles, pour les messages d'erreur : « conforme, ecarts, echec, indisponible ». */
    public static String nomsPossibles() {
        return Arrays.stream(values()).map(CasFactice::nom).collect(Collectors.joining(", "));
    }
}

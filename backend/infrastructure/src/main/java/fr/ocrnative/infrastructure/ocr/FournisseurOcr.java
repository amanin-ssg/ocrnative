package fr.ocrnative.infrastructure.ocr;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Valeurs possibles de {@code ocrnative.ocr.fournisseur}. L'adaptateur réel (#13) ajoutera la sienne ici :
 * le {@code switch} de {@link OcrConfiguration} cessera alors de compiler tant qu'il ne la traite pas.
 */
enum FournisseurOcr {
    FACTICE;

    String nom() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Sans tenir compte de la casse ni des espaces autour (une valeur venue d'un {@code .env}, par exemple). */
    static Optional<FournisseurOcr> depuisNom(String nom) {
        String cherche = nom.strip().toLowerCase(Locale.ROOT);
        return Arrays.stream(values()).filter(fournisseur -> fournisseur.nom().equals(cherche)).findFirst();
    }

    static String nomsPossibles() {
        return Arrays.stream(values()).map(FournisseurOcr::nom).collect(Collectors.joining(", "));
    }
}

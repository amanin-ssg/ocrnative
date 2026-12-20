package fr.ocrnative.domain.comparaison;

import fr.ocrnative.domain.identite.IdentiteDeclaree;
import fr.ocrnative.domain.ocr.ChampsLus;

import java.util.List;

/** Stub rouge (#93). */
public final class Comparaison {

    private Comparaison() {
    }

    public static ComparaisonIdentite de(IdentiteDeclaree identite, ChampsLus lus) {
        return new ComparaisonIdentite(List.of());
    }
}

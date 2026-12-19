package fr.ocrnative.domain.ocr;

/**
 * Résultat d'une lecture automatique de la carte, de même forme quel que soit le fournisseur.
 */
public sealed interface LectureOcr {

    record Reussie(ChampsLus champs) implements LectureOcr {
    }

    record Echouee(CauseEchecOcr cause) implements LectureOcr {
    }
}

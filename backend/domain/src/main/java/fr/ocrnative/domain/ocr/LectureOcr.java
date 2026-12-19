package fr.ocrnative.domain.ocr;

import java.util.Objects;

/**
 * Résultat d'une lecture automatique de la carte, de même forme quel que soit le fournisseur.
 */
public sealed interface LectureOcr {

    /** La carte a été lue : chacun des 6 champs est lu, absent ou illisible. */
    record Reussie(ChampsLus champs) implements LectureOcr {
        public Reussie {
            Objects.requireNonNull(champs, "champs");
        }
    }

    /** La lecture n'a pas abouti ; la cause dit si une relance peut réussir. */
    record Echouee(CauseEchecOcr cause) implements LectureOcr {
        public Echouee {
            Objects.requireNonNull(cause, "cause");
        }
    }
}

package fr.ocrnative.domain.decision;

import java.util.Objects;

/** Choix de l'agent pour un champ (#133) : retenir la saisie, la lecture, ou corriger. */
public sealed interface Choix {

    record RetenirSaisie() implements Choix {
    }

    record RetenirLecture() implements Choix {
    }

    record Corriger(Correction correction) implements Choix {

        public Corriger {
            Objects.requireNonNull(correction, "correction");
        }
    }
}

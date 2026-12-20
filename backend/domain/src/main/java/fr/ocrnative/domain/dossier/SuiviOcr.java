package fr.ocrnative.domain.dossier;

import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.ChampsLus;

import java.time.Instant;

/** Où en est la lecture automatique d'un dossier ; chaque état correspond à un {@link StatutDossier}. */
public sealed interface SuiviOcr {

    /** Nombre d'essais de lecture déjà commencés. */
    int essais();

    StatutDossier statut();

    static SuiviOcr premierEssai(Instant depot) {
        throw new UnsupportedOperationException("#80");
    }

    record EnAttente(int essais, Instant prochaineTentative) implements SuiviOcr {
        @Override
        public StatutDossier statut() {
            throw new UnsupportedOperationException("#80");
        }
    }

    record EnCours(int essais, Instant debut) implements SuiviOcr {
        @Override
        public StatutDossier statut() {
            throw new UnsupportedOperationException("#80");
        }
    }

    record Terminee(int essais, Instant debut, Instant fin, ChampsLus champs) implements SuiviOcr {
        @Override
        public StatutDossier statut() {
            throw new UnsupportedOperationException("#80");
        }
    }

    record EnEchec(int essais, Instant debut, Instant fin, CauseEchecOcr cause) implements SuiviOcr {
        @Override
        public StatutDossier statut() {
            throw new UnsupportedOperationException("#80");
        }
    }
}

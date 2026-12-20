package fr.ocrnative.domain.dossier;

import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.ChampsLus;

import java.time.Instant;
import java.util.Objects;

/**
 * Où en est la lecture automatique d'un dossier ; chaque état correspond à un {@link StatutDossier}.
 * Les transitions sont portées par {@link Dossier}.
 */
public sealed interface SuiviOcr {

    /** Nombre d'essais de lecture déjà commencés. */
    int essais();

    StatutDossier statut();

    /** Suivi d'un dossier qui vient d'être déposé : aucun essai, prêt dès l'instant du dépôt. */
    static SuiviOcr premierEssai(Instant depot) {
        return new EnAttente(0, depot);
    }

    /** {@link StatutDossier#SOUMIS} : en attente d'un essai, qui ne commence pas avant {@code prochaineTentative}. */
    record EnAttente(int essais, Instant prochaineTentative) implements SuiviOcr {
        public EnAttente {
            Objects.requireNonNull(prochaineTentative, "prochaineTentative");
            if (essais < 0) {
                throw new IllegalArgumentException("Nombre d'essais négatif : " + essais);
            }
        }

        @Override
        public StatutDossier statut() {
            return StatutDossier.SOUMIS;
        }
    }

    /** {@link StatutDossier#OCR_EN_COURS} : l'essai numéro {@code essais} a commencé à {@code debut}. */
    record EnCours(int essais, Instant debut) implements SuiviOcr {
        public EnCours {
            Objects.requireNonNull(debut, "debut");
            auMoinsUnEssai(essais);
        }

        @Override
        public StatutDossier statut() {
            return StatutDossier.OCR_EN_COURS;
        }
    }

    /** {@link StatutDossier#OCR_TERMINE} : la carte a été lue, avec les 6 valeurs obtenues. */
    record Terminee(int essais, Instant debut, Instant fin, ChampsLus champs) implements SuiviOcr {
        public Terminee {
            Objects.requireNonNull(debut, "debut");
            Objects.requireNonNull(fin, "fin");
            Objects.requireNonNull(champs, "champs");
            auMoinsUnEssai(essais);
        }

        @Override
        public StatutDossier statut() {
            return StatutDossier.OCR_TERMINE;
        }
    }

    /** {@link StatutDossier#OCR_ECHEC} : plus de relance ; {@code cause} est celle du dernier essai. */
    record EnEchec(int essais, Instant debut, Instant fin, CauseEchecOcr cause) implements SuiviOcr {
        public EnEchec {
            Objects.requireNonNull(debut, "debut");
            Objects.requireNonNull(fin, "fin");
            Objects.requireNonNull(cause, "cause");
            auMoinsUnEssai(essais);
        }

        @Override
        public StatutDossier statut() {
            return StatutDossier.OCR_ECHEC;
        }
    }

    private static void auMoinsUnEssai(int essais) {
        if (essais < 1) {
            throw new IllegalArgumentException("Une lecture commencée compte au moins un essai : " + essais);
        }
    }
}

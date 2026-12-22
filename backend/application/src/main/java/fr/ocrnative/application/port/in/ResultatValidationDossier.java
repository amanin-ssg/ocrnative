package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.saisie.CodeErreur;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;

import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Issue de la validation d'un dossier par l'agent (#134). */
public sealed interface ResultatValidationDossier {

    /** Le dossier est validé : son détail relu après l'écriture, statut VALIDE. */
    record Validee(DetailDossier detail) implements ResultatValidationDossier {

        public Validee {
            Objects.requireNonNull(detail, "detail");
            if (detail.statut() != StatutDossier.VALIDE) {
                throw new IllegalArgumentException("Un dossier validé est VALIDE : " + detail);
            }
        }
    }

    /** La décision est refusée, par champ, dans l'ordre du formulaire ; rien n'est écrit. */
    record Refusee(List<ErreurDeSaisie> erreurs) implements ResultatValidationDossier {

        public Refusee {
            erreurs = List.copyOf(erreurs);
            if (erreurs.isEmpty()) {
                throw new IllegalArgumentException("Un refus porte au moins une erreur");
            }
        }
    }

    /** Aucun dossier ne porte ce numéro. */
    record DossierInconnu() implements ResultatValidationDossier {
    }

    /**
     * Le dossier ne peut pas être validé : DOSSIER_NON_VALIDABLE (pas encore lu ou comparé) ou DOSSIER_DEJA_VALIDE
     * (y compris quand une autre validation est passée entre la lecture et l'écriture).
     */
    record NonValidable(CodeErreur code) implements ResultatValidationDossier {

        private static final Set<CodeErreur> CODES = Set.of(CodeErreur.DOSSIER_NON_VALIDABLE,
                CodeErreur.DOSSIER_DEJA_VALIDE);

        public NonValidable {
            Objects.requireNonNull(code, "code");
            if (!CODES.contains(code)) {
                throw new IllegalArgumentException("Code d'un dossier non validable : " + code);
            }
        }
    }
}

package fr.ocrnative.domain.decision;

import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.saisie.CodeErreur;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;

import java.time.Instant;
import java.util.List;

/** Issue de la décision de l'agent (#133). */
public sealed interface ResultatDecision {

    /** Le dossier passe au statut VALIDE, avec les 6 valeurs retenues dans l'ordre du formulaire. */
    record Acceptee(NumeroDossier numero, Instant valideLe, List<ValeurRetenue> valeurs) implements ResultatDecision {
    }

    /** La décision est refusée : erreurs par champ, dans l'ordre du formulaire, le contrôle manuel en dernier. */
    record Refusee(List<ErreurDeSaisie> erreurs) implements ResultatDecision {
    }

    /** Le dossier ne peut pas être validé dans son état : DOSSIER_NON_VALIDABLE ou DOSSIER_DEJA_VALIDE. */
    record NonValidable(CodeErreur code) implements ResultatDecision {
    }
}

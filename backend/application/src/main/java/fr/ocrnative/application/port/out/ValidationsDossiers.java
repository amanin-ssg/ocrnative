package fr.ocrnative.application.port.out;

import fr.ocrnative.domain.decision.DossierADecider;
import fr.ocrnative.domain.decision.ResultatDecision;
import fr.ocrnative.domain.dossier.NumeroDossier;

import java.util.Optional;

/** Port de la validation par l'agent (#134) : lecture de ce que le domaine juge, puis écriture de la décision. */
public interface ValidationsDossiers {

    /** Le dossier tel que le domaine doit le juger (#133), ou rien s'il est inconnu. */
    Optional<DossierADecider> aDecider(NumeroDossier numero);

    /**
     * Écrit, en une seule transaction, le statut VALIDE, l'instant de validation et les valeurs retenues, à condition
     * que le dossier ait encore le statut lu. Ne touche ni à la saisie, ni à la lecture, ni à la comparaison.
     *
     * @return faux, sans rien écrire, si le statut a changé depuis la lecture (autre validation passée entre-temps)
     */
    boolean enregistrer(DossierADecider lu, ResultatDecision.Acceptee validation);
}

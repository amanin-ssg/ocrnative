package fr.ocrnative.application.port.out;

import fr.ocrnative.application.port.in.DetailDossier;
import fr.ocrnative.domain.dossier.NumeroDossier;

import java.util.Optional;

/**
 * Port de lecture du détail d'un dossier pour la vue agent (#114), distinct du port {@link Dossiers} d'écriture.
 * Comme {@link ResumesDossiers}, il renvoie le modèle de lecture défini dans port.in, de la base à l'adaptateur web.
 */
public interface DetailsDossiers {

    /**
     * Détail du dossier, ou rien s'il est inconnu. La comparaison est lue telle qu'elle a été enregistrée (#94),
     * jamais recalculée.
     */
    Optional<DetailDossier> detail(NumeroDossier numero);
}

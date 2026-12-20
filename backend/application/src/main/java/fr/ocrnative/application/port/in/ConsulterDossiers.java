package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.dossier.StatutDossier;

import java.util.List;
import java.util.Optional;

/**
 * Cas d'usage : l'agent consulte la liste des dossiers déposés (#103), en lecture seule.
 */
public interface ConsulterDossiers {

    /**
     * Résumés de tous les dossiers, ou de ceux qui ont le statut donné, du plus récent au plus ancien
     * (numéro décroissant : année, puis séquence). Pas de pagination (POC).
     */
    List<ResumeDossier> consulter(Optional<StatutDossier> statut);
}

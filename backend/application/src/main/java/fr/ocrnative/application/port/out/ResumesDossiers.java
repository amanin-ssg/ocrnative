package fr.ocrnative.application.port.out;

import fr.ocrnative.application.port.in.ResumeDossier;
import fr.ocrnative.domain.dossier.StatutDossier;

import java.util.List;
import java.util.Optional;

/**
 * Port de lecture des résumés de dossiers pour la vue agent (#103), distinct du port {@link Dossiers} d'écriture :
 * il ne lit aucune donnée d'identité. Il renvoie volontairement {@link ResumeDossier}, défini dans port.in : le résumé
 * est le même modèle de lecture de bout en bout, de la base à l'adaptateur web, qui ne dépend que de port.in.
 */
public interface ResumesDossiers {

    /**
     * Résumés de tous les dossiers, ou de ceux qui ont le statut donné, du plus récent au plus ancien (année
     * décroissante, puis séquence décroissante). Le nombre de champs en erreur vient de la comparaison enregistrée
     * (#94) : inconnu tant qu'elle n'existe pas.
     */
    List<ResumeDossier> lister(Optional<StatutDossier> statut);
}

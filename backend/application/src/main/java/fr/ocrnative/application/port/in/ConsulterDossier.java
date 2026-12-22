package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.dossier.NumeroDossier;

import java.util.Optional;

/**
 * Cas d'usage : l'agent consulte le détail d'un dossier (#114), en lecture seule.
 */
public interface ConsulterDossier {

    /**
     * Détail du dossier, ou rien si aucun dossier ne porte ce numéro. Une panne de la base lève une exception :
     * elle ne se confond pas avec un dossier inconnu.
     */
    Optional<DetailDossier> consulter(NumeroDossier numero);
}

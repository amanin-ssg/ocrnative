package fr.ocrnative.application.port.out;

import fr.ocrnative.domain.dossier.NumeroDossier;

import java.util.Optional;

/** Port de lecture de la pièce d'un dossier, pour l'afficher à l'agent (#116). */
public interface PiecesDossiers {

    /** Type et référence de stockage de la pièce du dossier, ou rien si le dossier est inconnu. */
    Optional<PieceStockee> piece(NumeroDossier numero);
}

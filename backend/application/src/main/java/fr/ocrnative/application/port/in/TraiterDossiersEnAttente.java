package fr.ocrnative.application.port.in;

import java.util.List;

/**
 * Port entrant : un cycle du traitement de lecture automatique, appelé à intervalle régulier.
 */
public interface TraiterDossiersEnAttente {

    /**
     * Abandonne les lectures perdues, puis réserve un lot de dossiers prêts, lit leur pièce et enregistre l'issue.
     *
     * @return les transitions faites pendant le cycle, dans l'ordre
     */
    List<TransitionOcr> traiterUnCycle();
}

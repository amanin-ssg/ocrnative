package fr.ocrnative.application.port.in;

import java.util.List;
import java.util.function.Consumer;

/**
 * Port entrant : un cycle du traitement de lecture automatique, appelé à intervalle régulier.
 */
public interface TraiterDossiersEnAttente {

    /**
     * Abandonne les lectures perdues, puis réserve un lot de dossiers prêts, lit leur pièce et enregistre l'issue.
     *
     * @param aChaqueTransition appelé dès qu'une transition est enregistrée, dans l'ordre : OCR_EN_COURS dès la
     *                          réservation, avant la lecture, puis l'issue après la lecture (#90)
     * @return les transitions faites pendant le cycle, dans l'ordre
     */
    List<TransitionOcr> traiterUnCycle(Consumer<TransitionOcr> aChaqueTransition);

    default List<TransitionOcr> traiterUnCycle() {
        return traiterUnCycle(transition -> {
        });
    }
}

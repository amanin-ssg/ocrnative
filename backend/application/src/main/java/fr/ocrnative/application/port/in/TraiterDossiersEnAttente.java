package fr.ocrnative.application.port.in;

import java.util.List;
import java.util.function.Consumer;

/**
 * Port entrant : un cycle du traitement de lecture automatique, appelé à intervalle régulier.
 */
public interface TraiterDossiersEnAttente {

    /**
     * Abandonne les lectures perdues, compare les dossiers lus avant #94 qui n'ont pas encore de comparaison
     * (rattrapage), puis réserve un lot de dossiers prêts, lit leur pièce et enregistre l'issue, avec la comparaison
     * quand la lecture réussit.
     *
     * @param aChaqueEvenement appelé dès qu'un événement est enregistré, dans l'ordre : OCR_EN_COURS dès la
     *                         réservation, avant la lecture (#90), puis l'issue après la lecture, suivie de sa
     *                         comparaison si le dossier est OCR_TERMINE
     * @return les événements du cycle, dans l'ordre
     */
    List<EvenementDeLecture> traiterUnCycle(Consumer<? super EvenementDeLecture> aChaqueEvenement);

    default List<EvenementDeLecture> traiterUnCycle() {
        return traiterUnCycle(evenement -> {
        });
    }
}

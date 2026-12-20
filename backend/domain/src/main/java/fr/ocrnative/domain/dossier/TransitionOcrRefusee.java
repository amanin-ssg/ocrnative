package fr.ocrnative.domain.dossier;

/** Transition du cycle de lecture interdite depuis le statut courant du dossier. */
public class TransitionOcrRefusee extends IllegalStateException {

    TransitionOcrRefusee(NumeroDossier numero, String action, StatutDossier statut) {
        super("Transition refusée pour le dossier " + numero.valeur() + " : " + action + " depuis " + statut);
    }
}

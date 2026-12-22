package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.dossier.NumeroDossier;

/** Cas d'usage : l'agent affiche le document déposé pour un dossier (#116), en lecture seule. */
public interface ConsulterDocument {

    /**
     * L'image du document, ou la raison de son absence. Un PDF dont la page ne peut pas être rendue lève
     * {@link fr.ocrnative.application.port.out.RenduImpossible} ; une panne de la base lève aussi une exception.
     */
    DocumentDuDossier consulter(NumeroDossier numero);
}

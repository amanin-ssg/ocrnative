package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.dossier.NumeroDossier;

/**
 * Ce qu'un cycle de traitement annonce, sans aucune donnée personnelle : une transition du cycle de lecture,
 * ou la comparaison enregistrée d'un dossier lu (#94).
 */
public sealed interface EvenementDeLecture permits TransitionOcr, ComparaisonEnregistree {

    NumeroDossier numero();
}

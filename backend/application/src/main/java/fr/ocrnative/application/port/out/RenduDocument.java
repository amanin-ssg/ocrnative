package fr.ocrnative.application.port.out;

/**
 * Port de rendu d'un PDF en image (#116) : le domaine et l'application ne connaissent pas la bibliothèque PDF.
 */
public interface RenduDocument {

    /**
     * Rendu PNG de la première page du PDF (le dépôt garantit une seule page).
     *
     * @throws RenduImpossible si le PDF ne peut pas être lu ou rendu
     */
    byte[] premierePageEnPng(byte[] pdf);
}

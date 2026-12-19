package fr.ocrnative.application.port.in;

/**
 * Cas d'usage : l'usager dépose son identité et le recto de sa CNI pour créer un dossier.
 */
public interface DeposerDossier {

    ResultatDepot deposer(DemandeDepot demande);
}

package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.dossier.TypeDocument;

/**
 * Document d'un dossier tel que l'agent le voit (#116) : toujours une image, ou la raison de son absence.
 */
public sealed interface DocumentDuDossier {

    /**
     * Image à afficher : le fichier déposé s'il est en JPEG ou PNG, le rendu PNG de sa page s'il est en PDF.
     *
     * @param type JPEG ou PNG, jamais PDF
     */
    record Image(TypeDocument type, byte[] octets) implements DocumentDuDossier {
    }

    /** Aucun dossier ne porte ce numéro. */
    record DossierInconnu() implements DocumentDuDossier {
    }

    /** Le dossier existe, mais le fichier de sa pièce n'est plus dans le stockage. */
    record PieceIntrouvable() implements DocumentDuDossier {
    }
}

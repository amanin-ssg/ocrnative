package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.dossier.TypeDocument;

import java.util.Objects;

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

        public Image {
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(octets, "octets");
            if (type == TypeDocument.PDF) {
                throw new IllegalArgumentException("Une image est en JPEG ou en PNG : un PDF est rendu avant");
            }
            if (octets.length == 0) {
                throw new IllegalArgumentException("Image vide");
            }
            octets = octets.clone();
        }

        @Override
        public byte[] octets() {
            return octets.clone();
        }

        /** Le contenu est une donnée personnelle : seuls le type et la taille apparaissent. */
        @Override
        public String toString() {
            return "Image[" + type + ", " + octets.length + " octets]";
        }
    }

    /** Aucun dossier ne porte ce numéro. */
    record DossierInconnu() implements DocumentDuDossier {
    }

    /** Le dossier existe, mais le fichier de sa pièce n'est plus dans le stockage. */
    record PieceIntrouvable() implements DocumentDuDossier {
    }
}

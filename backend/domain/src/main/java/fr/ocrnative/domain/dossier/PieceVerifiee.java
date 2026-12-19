package fr.ocrnative.domain.dossier;

import fr.ocrnative.domain.saisie.CodeErreur;

import java.util.Objects;

import java.util.function.Function;

/**
 * Pièce qui respecte les règles d'US-6.1, pas encore stockée.
 * Règles, dans l'ordre (docs/regles-piece-jointe.csv) : fichier joint, non vide, de type JPEG, PNG ou PDF
 * détecté par le contenu, pas plus lourd que la taille maximale, lisible, et PDF d'une seule page.
 */
public record PieceVerifiee(TypeDocument type, long taille, int nombreDePages, Empreinte empreinte) {

    public PieceVerifiee {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(empreinte, "empreinte");
    }

    /** Issue de la vérification : la pièce, ou le premier code d'erreur. */
    public sealed interface Verification {
        record Conforme(PieceVerifiee piece) implements Verification {
        }

        record Refusee(CodeErreur code) implements Verification {
        }
    }

    /**
     * @param contenu  contenu du fichier, null si aucun fichier n'est joint
     * @param analyse  analyse du contenu (port de l'application), appelée seulement pour un fichier non vide
     */
    public static Verification verifier(byte[] contenu, Function<byte[], AnalyseFichier> analyse, TailleMaximale tailleMaximale) {
        if (contenu == null) {
            return new Verification.Refusee(CodeErreur.FICHIER_OBLIGATOIRE);
        }
        if (contenu.length == 0) {
            return new Verification.Refusee(CodeErreur.FICHIER_ILLISIBLE);
        }
        AnalyseFichier resultat = analyse.apply(contenu);
        if (resultat.type().isEmpty()) {
            return new Verification.Refusee(CodeErreur.FORMAT_NON_ACCEPTE);
        }
        if (tailleMaximale.estDepasseePar(contenu.length)) {
            return new Verification.Refusee(CodeErreur.FICHIER_TROP_LOURD);
        }
        TypeDocument type = resultat.type().get();
        // Un PDF sans page ne peut pas montrer le recto : il est traité comme illisible.
        if (!resultat.lisible() || (type == TypeDocument.PDF && resultat.nombreDePages() == 0)) {
            return new Verification.Refusee(CodeErreur.FICHIER_ILLISIBLE);
        }
        if (type == TypeDocument.PDF && resultat.nombreDePages() > 1) {
            return new Verification.Refusee(CodeErreur.PDF_PLUSIEURS_PAGES);
        }
        return new Verification.Conforme(
                new PieceVerifiee(type, contenu.length, resultat.nombreDePages(), Empreinte.de(contenu)));
    }

    public PieceJointe stockeeSous(ReferenceStockage reference) {
        return new PieceJointe(type, taille, nombreDePages, empreinte, reference);
    }
}

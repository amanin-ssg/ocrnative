package fr.ocrnative.domain.dossier;

import fr.ocrnative.domain.saisie.CodeErreur;

import java.util.Objects;
import java.util.Optional;

/**
 * Pièce qui respecte les règles d'US-6.1, pas encore stockée.
 * Règles, dans l'ordre (docs/regles-piece-jointe.csv) : fichier joint, non vide, de type JPEG, PNG ou PDF
 * détecté par le contenu, pas plus lourd que la taille maximale, lisible, et PDF d'une seule page.
 * <p>
 * Le fichier vide est refusé comme illisible avant tout contrôle de format (arbitrage BO de #56) ; le front,
 * qui juge le format sur l'extension, peut répondre FORMAT_NON_ACCEPTE pour un fichier vide au mauvais format.
 * Sans effet visible : le front refuse ce fichier avant tout envoi.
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
     * @param analyse  analyse du contenu : la signature seulement pour un fichier non vide,
     *                 l'analyse complète seulement si le type et la taille sont acceptés
     */
    public static Verification verifier(byte[] contenu, AnalyseContenu analyse, TailleMaximale tailleMaximale) {
        if (contenu == null) {
            return new Verification.Refusee(CodeErreur.FICHIER_OBLIGATOIRE);
        }
        if (contenu.length == 0) {
            return new Verification.Refusee(CodeErreur.FICHIER_ILLISIBLE);
        }
        Optional<TypeDocument> typeDetecte = analyse.detecterType(contenu);
        if (typeDetecte.isEmpty()) {
            return new Verification.Refusee(CodeErreur.FORMAT_NON_ACCEPTE);
        }
        if (tailleMaximale.estDepasseePar(contenu.length)) {
            return new Verification.Refusee(CodeErreur.FICHIER_TROP_LOURD);
        }
        TypeDocument type = typeDetecte.get();
        AnalyseFichier resultat = analyse.analyser(contenu, type);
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

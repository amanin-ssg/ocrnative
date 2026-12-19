package fr.ocrnative.domain.dossier;

import fr.ocrnative.domain.saisie.CodeErreur;

import java.util.function.Function;

/**
 * Pièce qui respecte les règles d'US-6.1, pas encore stockée.
 */
public record PieceVerifiee(TypeDocument type, long taille, int nombreDePages, Empreinte empreinte) {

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
        throw new UnsupportedOperationException("à implémenter");
    }

    public PieceJointe stockeeSous(ReferenceStockage reference) {
        return new PieceJointe(type, taille, nombreDePages, empreinte, reference);
    }
}

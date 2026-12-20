package fr.ocrnative.application.port.out;

/** Le fichier d'une pièce stockée n'existe plus ou ne peut pas être lu. */
public class PieceIntrouvable extends RuntimeException {

    public PieceIntrouvable(String message, Throwable cause) {
        super(message, cause);
    }
}

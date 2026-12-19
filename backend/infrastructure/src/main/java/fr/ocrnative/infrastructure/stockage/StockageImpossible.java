package fr.ocrnative.infrastructure.stockage;

/**
 * Le fichier d'une pièce n'a pas pu être écrit ou supprimé.
 */
public class StockageImpossible extends RuntimeException {

    public StockageImpossible(String message, Throwable cause) {
        super(message, cause);
    }
}

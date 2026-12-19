package fr.ocrnative.infrastructure.ocr.factice;

/**
 * Fixture du faux fournisseur absente ou mal formée : l'application ne démarre pas.
 */
public class FixtureOcrInvalide extends RuntimeException {

    public FixtureOcrInvalide(String message) {
        super(message);
    }

    public FixtureOcrInvalide(String message, Throwable cause) {
        super(message, cause);
    }
}

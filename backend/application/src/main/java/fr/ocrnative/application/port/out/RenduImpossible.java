package fr.ocrnative.application.port.out;

/** La page d'un PDF n'a pas pu être rendue en image. Le message ne contient jamais le contenu du document. */
public class RenduImpossible extends RuntimeException {

    public RenduImpossible(String message, Throwable cause) {
        super(message, cause);
    }
}

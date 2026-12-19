package fr.ocrnative.domain.identite;

import fr.ocrnative.domain.saisie.CodeErreur;

import java.util.function.Function;

/**
 * Issue de la vérification d'un champ : la valeur conforme, ou le premier code d'erreur rencontré.
 */
sealed interface Verification<T> {

    record Conforme<T>(T valeur) implements Verification<T> {
    }

    record NonConforme<T>(CodeErreur code) implements Verification<T> {
    }

    static <T> Verification<T> conforme(T valeur) {
        return new Conforme<>(valeur);
    }

    static <T> Verification<T> nonConforme(CodeErreur code) {
        return new NonConforme<>(code);
    }

    default <U> Verification<U> puis(Function<T, Verification<U>> suite) {
        return switch (this) {
            case Conforme<T> conforme -> suite.apply(conforme.valeur());
            case NonConforme<T> nonConforme -> nonConforme(nonConforme.code());
        };
    }
}

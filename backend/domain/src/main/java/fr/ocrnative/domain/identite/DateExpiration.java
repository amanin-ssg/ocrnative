package fr.ocrnative.domain.identite;

import java.time.LocalDate;
import java.util.Optional;

import static fr.ocrnative.domain.identite.CodeErreur.DOCUMENT_EXPIRE;
import static fr.ocrnative.domain.identite.CodeErreur.EXPIRATION_AVANT_NAISSANCE;

/**
 * Date d'expiration : aujourd'hui ou plus tard, et strictement après la date de naissance
 * (vérifié seulement si la date de naissance est une date existante).
 */
public final class DateExpiration extends ValeurSaisie<SaisieDate, LocalDate> {

    private DateExpiration(SaisieDate brute, LocalDate valeur) {
        super(brute, valeur);
    }

    static Verification<DateExpiration> depuis(SaisieDate brute, LocalDate aujourdhui, Optional<LocalDate> naissance) {
        return Dates.verifier(brute).puis(date -> {
            if (date.isBefore(aujourdhui)) {
                return Verification.nonConforme(DOCUMENT_EXPIRE);
            }
            if (naissance.filter(dateDeNaissance -> !date.isAfter(dateDeNaissance)).isPresent()) {
                return Verification.nonConforme(EXPIRATION_AVANT_NAISSANCE);
            }
            return Verification.conforme(new DateExpiration(brute, date));
        });
    }
}

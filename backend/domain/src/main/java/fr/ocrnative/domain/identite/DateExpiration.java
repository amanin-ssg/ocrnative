package fr.ocrnative.domain.identite;

import java.time.LocalDate;

public final class DateExpiration extends ValeurSaisie<SaisieDate, LocalDate> {

    private DateExpiration(SaisieDate brute, LocalDate valeur) {
        super(brute, valeur);
    }
}

package fr.ocrnative.domain.identite;

import java.time.LocalDate;

public final class DateDeNaissance extends ValeurSaisie<SaisieDate, LocalDate> {

    private DateDeNaissance(SaisieDate brute, LocalDate valeur) {
        super(brute, valeur);
    }
}

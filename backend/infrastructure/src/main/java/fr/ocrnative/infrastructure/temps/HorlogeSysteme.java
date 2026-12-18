package fr.ocrnative.infrastructure.temps;

import fr.ocrnative.domain.Horloge;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Adaptateur du port {@link Horloge} sur l'horloge système.
 */
public class HorlogeSysteme implements Horloge {

    private final Clock horloge;

    public HorlogeSysteme(Clock horloge) {
        this.horloge = horloge;
    }

    @Override
    public LocalDate aujourdhui() {
        throw new UnsupportedOperationException("à implémenter");
    }
}

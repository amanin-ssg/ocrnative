package fr.ocrnative.infrastructure.temps;

import fr.ocrnative.domain.Horloge;

import java.time.Clock;
import java.time.Instant;

/**
 * Adaptateur du port {@link Horloge} sur l'horloge système.
 * La date du jour reste celle de Paris ({@link Horloge#aujourdhui()}), quel que soit le fuseau du serveur.
 */
class HorlogeSysteme implements Horloge {

    private final Clock horloge;

    HorlogeSysteme(Clock horloge) {
        this.horloge = horloge;
    }

    @Override
    public Instant maintenant() {
        return horloge.instant();
    }
}

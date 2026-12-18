package fr.ocrnative.infrastructure.temps;

import fr.ocrnative.domain.Horloge;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Adaptateur du port {@link Horloge} sur l'horloge système.
 * La date du jour est celle de Paris, quel que soit le fuseau du serveur (souvent UTC en conteneur).
 */
public class HorlogeSysteme implements Horloge {

    static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    private final Clock horloge;

    public HorlogeSysteme(Clock horloge) {
        this.horloge = horloge;
    }

    @Override
    public LocalDate aujourdhui() {
        return LocalDate.ofInstant(horloge.instant(), PARIS);
    }
}

package fr.ocrnative.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Port : donne l'instant présent. Le domaine ne lit jamais l'heure système lui-même,
 * pour que ses règles de dates et de délais restent testables avec une horloge figée.
 */
@FunctionalInterface
public interface Horloge {

    /** Fuseau de référence des dates métier (date du jour, jour de soumission), quel que soit celui du serveur. */
    ZoneId PARIS = ZoneId.of("Europe/Paris");

    Instant maintenant();

    /** Date du jour à Paris. */
    default LocalDate aujourdhui() {
        return jourDe(maintenant());
    }

    /** Jour, à Paris, d'un instant. */
    static LocalDate jourDe(Instant instant) {
        throw new UnsupportedOperationException("#80");
    }
}

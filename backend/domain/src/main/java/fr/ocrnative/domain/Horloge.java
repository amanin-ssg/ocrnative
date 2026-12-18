package fr.ocrnative.domain;

import java.time.LocalDate;

/**
 * Port : donne la date du jour. Le domaine ne lit jamais l'heure système lui-même,
 * pour que ses règles de dates restent testables avec une horloge figée.
 */
@FunctionalInterface
public interface Horloge {

    LocalDate aujourdhui();
}

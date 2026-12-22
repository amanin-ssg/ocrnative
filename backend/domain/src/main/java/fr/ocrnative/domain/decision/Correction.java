package fr.ocrnative.domain.decision;

import fr.ocrnative.domain.identite.SaisieDate;

import java.util.Objects;

/** Valeur brute saisie par l'agent pour corriger un champ : un texte, ou une date en jour / mois / année. */
public sealed interface Correction {

    record Texte(String brute) implements Correction {

        public Texte {
            Objects.requireNonNull(brute, "brute");
        }

        @Override
        public String toString() {
            return "Correction.Texte[masquée]";
        }
    }

    record Date(SaisieDate brute) implements Correction {

        public Date {
            Objects.requireNonNull(brute, "brute");
        }

        @Override
        public String toString() {
            return "Correction.Date[masquée]";
        }
    }
}

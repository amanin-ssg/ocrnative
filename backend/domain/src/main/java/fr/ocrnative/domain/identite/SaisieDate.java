package fr.ocrnative.domain.identite;

/**
 * Date telle que saisie, en trois parties (jour, mois, année). Une partie absente vaut null ou "".
 */
public record SaisieDate(String jour, String mois, String annee) {
}

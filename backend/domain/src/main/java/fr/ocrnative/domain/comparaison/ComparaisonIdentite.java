package fr.ocrnative.domain.comparaison;

import fr.ocrnative.domain.saisie.Champ;

import java.util.List;

/** Stub rouge (#93). */
public record ComparaisonIdentite(List<ComparaisonChamp> champs) {

    public long nombreDErreurs() {
        return -1;
    }

    public boolean toutEstConforme() {
        return false;
    }

    public ComparaisonChamp champ(Champ champ) {
        return null;
    }
}

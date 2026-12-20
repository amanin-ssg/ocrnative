package fr.ocrnative.domain.comparaison;

import fr.ocrnative.domain.saisie.Champ;

import java.util.Optional;

/** Stub rouge (#93). */
public record ComparaisonChamp(Champ champ, String saisie, Optional<String> lue, Optional<MotifEcart> motif) {

    public Verdict verdict() {
        return null;
    }
}

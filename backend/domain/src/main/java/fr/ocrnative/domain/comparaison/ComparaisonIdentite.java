package fr.ocrnative.domain.comparaison;

import fr.ocrnative.domain.saisie.Champ;

import java.util.List;

/** Résultat de la comparaison des 6 champs lus, dans l'ordre du formulaire (#93). */
public record ComparaisonIdentite(List<ComparaisonChamp> champs) {

    public ComparaisonIdentite {
        champs = List.copyOf(champs);
    }

    /** Nombre de champs en erreur, affiché par la liste de l'agent (#10). */
    public long nombreDErreurs() {
        return champs.stream().filter(champ -> champ.verdict() == Verdict.EN_ERREUR).count();
    }

    public boolean toutEstConforme() {
        return nombreDErreurs() == 0;
    }

    public ComparaisonChamp champ(Champ champ) {
        return champs.stream().filter(compare -> compare.champ() == champ).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Champ non comparé : " + champ));
    }
}

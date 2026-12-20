package fr.ocrnative.domain.comparaison;

import fr.ocrnative.domain.saisie.Champ;

import java.util.List;

/** Résultat de la comparaison des 6 champs lus, dans l'ordre du formulaire (#93). */
public record ComparaisonIdentite(List<ComparaisonChamp> champs) {

    /** Les champs comparés, dans l'ordre du formulaire ; le nom d'usage n'en fait pas partie. */
    public static final List<Champ> CHAMPS_COMPARES = List.of(Champ.NOM_DE_NAISSANCE, Champ.PRENOMS,
            Champ.DATE_DE_NAISSANCE, Champ.LIEU_DE_NAISSANCE, Champ.NUMERO_DOCUMENT, Champ.DATE_EXPIRATION);

    /** Garde utile à la relecture depuis la base (#94) : 6 champs, chacun une fois, dans l'ordre du formulaire. */
    public ComparaisonIdentite {
        champs = List.copyOf(champs);
        if (!champs.stream().map(ComparaisonChamp::champ).toList().equals(CHAMPS_COMPARES)) {
            throw new IllegalArgumentException("Une comparaison porte sur " + CHAMPS_COMPARES + ", dans cet ordre : "
                    + champs.stream().map(ComparaisonChamp::champ).toList());
        }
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

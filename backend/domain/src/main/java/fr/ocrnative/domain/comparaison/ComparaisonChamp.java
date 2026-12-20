package fr.ocrnative.domain.comparaison;

import fr.ocrnative.domain.saisie.Champ;

import java.util.Objects;
import java.util.Optional;

/**
 * Un champ comparé (#93) : la valeur saisie (normalisée par #40, telle qu'affichée à l'usager), le texte brut lu
 * (rien si le champ n'a pas été lu) et, pour un champ en erreur, son motif. Le verdict se déduit du motif.
 */
public record ComparaisonChamp(Champ champ, String saisie, Optional<String> lue, Optional<MotifEcart> motif) {

    public ComparaisonChamp {
        Objects.requireNonNull(champ, "champ");
        Objects.requireNonNull(saisie, "saisie");
        Objects.requireNonNull(lue, "lue");
        Objects.requireNonNull(motif, "motif");
        boolean nonLu = motif.filter(m -> m == MotifEcart.NON_LU_ABSENT || m == MotifEcart.NON_LU_ILLISIBLE).isPresent();
        if (lue.isEmpty() != nonLu) {
            throw new IllegalArgumentException("Seul un champ non lu (absent ou illisible) est sans valeur lue : " + champ);
        }
    }

    public Verdict verdict() {
        return motif.isPresent() ? Verdict.EN_ERREUR : Verdict.CONFORME;
    }

    /** Les valeurs saisie et lue sont des données personnelles : elles n'apparaissent pas dans les journaux. */
    @Override
    public String toString() {
        return "ComparaisonChamp[" + champ + ", " + verdict() + motif.map(m -> ", " + m).orElse("") + "]";
    }
}

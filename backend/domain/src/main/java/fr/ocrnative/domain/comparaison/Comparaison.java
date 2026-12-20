package fr.ocrnative.domain.comparaison;

import fr.ocrnative.domain.identite.IdentiteDeclaree;
import fr.ocrnative.domain.ocr.ChampsLus;
import fr.ocrnative.domain.ocr.ValeurLue;
import fr.ocrnative.domain.saisie.Champ;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * Comparaison champ par champ de l'identité déclarée et des champs lus (#93). Le nom d'usage n'est pas comparé :
 * il est facultatif et l'OCR ne le lit pas.
 */
public final class Comparaison {

    /** Format d'affichage des dates saisies, celui du formulaire. */
    private static final DateTimeFormatter JJ_MM_AAAA = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private Comparaison() {
    }

    public static ComparaisonIdentite de(IdentiteDeclaree identite, ChampsLus lus) {
        return new ComparaisonIdentite(List.of(
                texte(Champ.NOM_DE_NAISSANCE, identite.nomDeNaissance().valeur(), lus.nomDeNaissance()),
                texte(Champ.PRENOMS, identite.prenoms().valeur(), lus.prenoms()),
                date(Champ.DATE_DE_NAISSANCE, identite.dateDeNaissance().valeur(), lus.dateDeNaissance()),
                texte(Champ.LIEU_DE_NAISSANCE, identite.lieuDeNaissance().valeur(), lus.lieuDeNaissance()),
                comparer(Champ.NUMERO_DOCUMENT, identite.numeroDocument().valeur(), lus.numeroDocument(),
                        Normalisation::comparerNumeros),
                date(Champ.DATE_EXPIRATION, identite.dateExpiration().valeur(), lus.dateExpiration())));
    }

    private static ComparaisonChamp texte(Champ champ, String saisie, ValeurLue lue) {
        return comparer(champ, saisie, lue, Normalisation::comparerTextes);
    }

    private static ComparaisonChamp date(Champ champ, LocalDate saisie, ValeurLue lue) {
        return comparer(champ, JJ_MM_AAAA.format(saisie), lue, (affichee, texte) -> Normalisation.comparerDates(saisie, texte));
    }

    private static ComparaisonChamp comparer(Champ champ, String saisie, ValeurLue lue,
                                             BiFunction<String, String, ResultatComparaison> regle) {
        return switch (lue) {
            case ValeurLue.Absente absente -> nonLu(champ, saisie, MotifEcart.NON_LU_ABSENT);
            case ValeurLue.Illisible illisible -> nonLu(champ, saisie, MotifEcart.NON_LU_ILLISIBLE);
            case ValeurLue.Lue(String texte) -> new ComparaisonChamp(champ, saisie, Optional.of(texte),
                    motif(regle.apply(saisie, texte)));
        };
    }

    private static ComparaisonChamp nonLu(Champ champ, String saisie, MotifEcart motif) {
        return new ComparaisonChamp(champ, saisie, Optional.empty(), Optional.of(motif));
    }

    private static Optional<MotifEcart> motif(ResultatComparaison resultat) {
        return switch (resultat) {
            case EGALES -> Optional.empty();
            case DIFFERENTES -> Optional.of(MotifEcart.VALEURS_DIFFERENTES);
            case NON_INTERPRETABLE -> Optional.of(MotifEcart.DATE_NON_INTERPRETABLE);
        };
    }
}

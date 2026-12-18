package fr.ocrnative.domain.identite;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.regex.Pattern;

import static fr.ocrnative.domain.identite.CodeErreur.DATE_INEXISTANTE;
import static fr.ocrnative.domain.identite.CodeErreur.DATE_MAL_FORMEE;
import static fr.ocrnative.domain.identite.CodeErreur.OBLIGATOIRE;

/**
 * Règles communes des dates (US-5.3), dans l'ordre : obligatoire, bien formée, existante.
 */
final class Dates {

    private static final Pattern JOUR_OU_MOIS = Pattern.compile("[0-9]{1,2}");
    private static final Pattern ANNEE = Pattern.compile("[0-9]{4}");

    private Dates() {
    }

    static Verification<LocalDate> verifier(SaisieDate saisie) {
        if (saisie == null) {
            return Verification.nonConforme(OBLIGATOIRE);
        }
        String jour = Texte.normaliser(saisie.jour());
        String mois = Texte.normaliser(saisie.mois());
        String annee = Texte.normaliser(saisie.annee());
        if (jour.isEmpty() || mois.isEmpty() || annee.isEmpty()) {
            return Verification.nonConforme(OBLIGATOIRE);
        }
        if (!JOUR_OU_MOIS.matcher(jour).matches() || !JOUR_OU_MOIS.matcher(mois).matches()
                || !ANNEE.matcher(annee).matches()) {
            return Verification.nonConforme(DATE_MAL_FORMEE);
        }
        try {
            return Verification.conforme(LocalDate.of(Integer.parseInt(annee), Integer.parseInt(mois), Integer.parseInt(jour)));
        } catch (DateTimeException dateInexistante) {
            return Verification.nonConforme(DATE_INEXISTANTE);
        }
    }
}

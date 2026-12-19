package fr.ocrnative.domain.identite;

import java.time.LocalDate;

import static fr.ocrnative.domain.saisie.CodeErreur.AGE_MAXIMAL_DEPASSE;
import static fr.ocrnative.domain.saisie.CodeErreur.DATE_NAISSANCE_FUTURE;

/**
 * Date de naissance : strictement avant aujourd'hui, et âge de 120 ans au plus.
 */
public final class DateDeNaissance extends ValeurSaisie<SaisieDate, LocalDate> {

    static final int AGE_MAXIMAL = 120;

    private DateDeNaissance(SaisieDate brute, LocalDate valeur) {
        super(brute, valeur);
    }

    /**
     * Reconstitution par l'adaptateur de persistance, sans revalider : les dates dépendent du jour du dépôt.
     *
     * @apiNote réservé à la réhydratation de valeurs déjà validées ; toute nouvelle saisie passe par {@link IdentiteDeclaree#valider}.
     */
    public static DateDeNaissance reconstituer(SaisieDate brute, LocalDate valeur) {
        return new DateDeNaissance(brute, valeur);
    }

    static Verification<DateDeNaissance> depuis(SaisieDate brute, LocalDate aujourdhui) {
        return Dates.verifier(brute).puis(date -> {
            if (!date.isBefore(aujourdhui)) {
                return Verification.nonConforme(DATE_NAISSANCE_FUTURE);
            }
            if (date.isBefore(aujourdhui.minusYears(AGE_MAXIMAL))) {
                return Verification.nonConforme(AGE_MAXIMAL_DEPASSE);
            }
            return Verification.conforme(new DateDeNaissance(brute, date));
        });
    }
}

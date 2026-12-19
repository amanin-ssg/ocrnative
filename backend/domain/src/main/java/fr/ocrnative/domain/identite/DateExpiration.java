package fr.ocrnative.domain.identite;

import java.time.LocalDate;
import java.util.Optional;

import static fr.ocrnative.domain.saisie.CodeErreur.DOCUMENT_EXPIRE;
import static fr.ocrnative.domain.saisie.CodeErreur.EXPIRATION_AVANT_NAISSANCE;
import static fr.ocrnative.domain.saisie.CodeErreur.EXPIRATION_TROP_LOINTAINE;

/**
 * Date d'expiration : aujourd'hui ou plus tard, au plus aujourd'hui + 10 ans (durée de validité d'une CNI, #48),
 * et strictement après la date de naissance
 * (vérifié seulement si la date de naissance est une date existante).
 */
public final class DateExpiration extends ValeurSaisie<SaisieDate, LocalDate> {

    static final int VALIDITE_MAXIMALE_EN_ANNEES = 10;

    private DateExpiration(SaisieDate brute, LocalDate valeur) {
        super(brute, valeur);
    }

    /**
     * Reconstitution par l'adaptateur de persistance, sans revalider : les dates dépendent du jour du dépôt.
     *
     * @apiNote réservé à la réhydratation de valeurs déjà validées ; toute nouvelle saisie passe par {@link IdentiteDeclaree#valider}.
     */
    public static DateExpiration reconstituer(SaisieDate brute, LocalDate valeur) {
        return new DateExpiration(brute, valeur);
    }

    static Verification<DateExpiration> depuis(SaisieDate brute, LocalDate aujourdhui, Optional<LocalDate> naissance) {
        return Dates.verifier(brute).puis(date -> {
            if (date.isBefore(aujourdhui)) {
                return Verification.nonConforme(DOCUMENT_EXPIRE);
            }
            if (date.isAfter(aujourdhui.plusYears(VALIDITE_MAXIMALE_EN_ANNEES))) {
                return Verification.nonConforme(EXPIRATION_TROP_LOINTAINE);
            }
            if (naissance.filter(dateDeNaissance -> !date.isAfter(dateDeNaissance)).isPresent()) {
                return Verification.nonConforme(EXPIRATION_AVANT_NAISSANCE);
            }
            return Verification.conforme(new DateExpiration(brute, date));
        });
    }
}

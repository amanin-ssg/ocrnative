package fr.ocrnative.domain.identite;

import fr.ocrnative.domain.saisie.Champ;
import fr.ocrnative.domain.saisie.ErreurDeSaisie;

import fr.ocrnative.domain.Horloge;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Identité déclarée par l'usager, conforme aux règles de saisie partagées avec le front
 * (docs/regles-saisie-identite.csv). S'obtient par {@link #valider} ; le constructeur garantit
 * en plus l'invariant croisé : expiration strictement après la naissance.
 */
public record IdentiteDeclaree(
        NomDeNaissance nomDeNaissance,
        Optional<NomDUsage> nomDUsage,
        Prenoms prenoms,
        DateDeNaissance dateDeNaissance,
        LieuDeNaissance lieuDeNaissance,
        NumeroDocument numeroDocument,
        DateExpiration dateExpiration) {

    public IdentiteDeclaree {
        Objects.requireNonNull(nomDeNaissance, "nomDeNaissance");
        Objects.requireNonNull(nomDUsage, "nomDUsage");
        Objects.requireNonNull(prenoms, "prenoms");
        Objects.requireNonNull(dateDeNaissance, "dateDeNaissance");
        Objects.requireNonNull(lieuDeNaissance, "lieuDeNaissance");
        Objects.requireNonNull(numeroDocument, "numeroDocument");
        Objects.requireNonNull(dateExpiration, "dateExpiration");
        if (!dateExpiration.valeur().isAfter(dateDeNaissance.valeur())) {
            throw new IllegalArgumentException("La date d'expiration doit être après la date de naissance");
        }
    }

    /**
     * Vérifie tous les champs et renvoie l'identité, ou la liste complète des erreurs
     * (une par champ fautif, dans l'ordre du formulaire), sans s'arrêter à la première.
     */
    public static ResultatValidation valider(SaisieIdentite saisie, Horloge horloge) {
        LocalDate aujourdhui = horloge.aujourdhui();
        Collecteur collecteur = new Collecteur();

        NomDeNaissance nomDeNaissance = collecteur.retenir(Champ.NOM_DE_NAISSANCE, NomDeNaissance.depuis(saisie.nomDeNaissance()));
        Optional<NomDUsage> nomDUsage = collecteur.retenir(Champ.NOM_D_USAGE, NomDUsage.depuis(saisie.nomDUsage()));
        Prenoms prenoms = collecteur.retenir(Champ.PRENOMS, Prenoms.depuis(saisie.prenoms()));
        DateDeNaissance dateDeNaissance = collecteur.retenir(Champ.DATE_DE_NAISSANCE,
                DateDeNaissance.depuis(saisie.dateDeNaissance(), aujourdhui));
        LieuDeNaissance lieuDeNaissance = collecteur.retenir(Champ.LIEU_DE_NAISSANCE, LieuDeNaissance.depuis(saisie.lieuDeNaissance()));
        NumeroDocument numeroDocument = collecteur.retenir(Champ.NUMERO_DOCUMENT, NumeroDocument.depuis(saisie.numeroDocument()));
        DateExpiration dateExpiration = collecteur.retenir(Champ.DATE_EXPIRATION,
                DateExpiration.depuis(saisie.dateExpiration(), aujourdhui, dateExistante(saisie.dateDeNaissance())));

        if (collecteur.aDesErreurs()) {
            return new ResultatValidation.Invalide(collecteur.erreurs);
        }
        return new ResultatValidation.Valide(new IdentiteDeclaree(nomDeNaissance, nomDUsage, prenoms, dateDeNaissance,
                lieuDeNaissance, numeroDocument, dateExpiration));
    }

    /**
     * La comparaison avec la naissance ne vaut que si la naissance est une date existante, même fautive par ailleurs.
     * On rejoue volontairement {@link Dates#verifier} : la {@link DateDeNaissance} retenue est null quand la naissance
     * est future ou trop ancienne, alors que la règle EXPIRATION_AVANT_NAISSANCE doit encore s'appliquer.
     */
    private static Optional<LocalDate> dateExistante(SaisieDate naissance) {
        return Dates.verifier(naissance) instanceof Verification.Conforme<LocalDate> conforme
                ? Optional.of(conforme.valeur())
                : Optional.empty();
    }

    private static final class Collecteur {

        private final List<ErreurDeSaisie> erreurs = new ArrayList<>();

        <T> T retenir(Champ champ, Verification<T> verification) {
            return switch (verification) {
                case Verification.Conforme<T> conforme -> conforme.valeur();
                case Verification.NonConforme<T> nonConforme -> {
                    erreurs.add(new ErreurDeSaisie(champ, nonConforme.code()));
                    yield null;
                }
            };
        }

        boolean aDesErreurs() {
            return !erreurs.isEmpty();
        }
    }
}

package fr.ocrnative.domain.dossier;

import fr.ocrnative.domain.Horloge;
import fr.ocrnative.domain.comparaison.Comparaison;
import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.identite.IdentiteDeclaree;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.ocr.LectureOcr;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

/**
 * Agrégat dossier : identité déclarée (brute et normalisée), recto de la CNI, date de soumission
 * et suivi de la lecture automatique.
 */
public record Dossier(
        IdentifiantDossier id,
        NumeroDossier numero,
        LocalDate soumisLe,
        IdentiteDeclaree identite,
        PieceJointe piece,
        SuiviOcr ocr) {

    public Dossier {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(numero, "numero");
        Objects.requireNonNull(soumisLe, "soumisLe");
        Objects.requireNonNull(identite, "identite");
        Objects.requireNonNull(piece, "piece");
        Objects.requireNonNull(ocr, "ocr");
        if (numero.annee() != soumisLe.getYear()) {
            throw new IllegalArgumentException("Le numéro " + numero + " ne porte pas l'année de soumission " + soumisLe);
        }
    }

    /** Dossier déposé à l'instant {@code depot} : SOUMIS, prêt pour son premier essai de lecture. */
    public static Dossier soumettre(IdentifiantDossier id, NumeroDossier numero, Instant depot,
                                    IdentiteDeclaree identite, PieceJointe piece) {
        return new Dossier(id, numero, Horloge.jourDe(depot), identite, piece, SuiviOcr.premierEssai(depot));
    }

    /**
     * Comparaison de l'identité déclarée aux valeurs lues (#94) : seulement pour un dossier OCR_TERMINE, qui a
     * toujours la sienne. Un dossier en attente, en lecture ou en échec n'en a pas.
     */
    public Optional<ComparaisonIdentite> comparer() {
        return ocr instanceof SuiviOcr.Terminee terminee
                ? Optional.of(Comparaison.de(identite, terminee.champs()))
                : Optional.empty();
    }

    public StatutDossier statut() {
        return ocr.statut();
    }

    /** SOUMIS → OCR_EN_COURS, à partir de l'instant de la prochaine tentative : un essai de plus, début horodaté. */
    public Dossier commencerLecture(Instant maintenant) {
        if (!(ocr instanceof SuiviOcr.EnAttente attente) || maintenant.isBefore(attente.prochaineTentative())) {
            throw refus("commencer la lecture");
        }
        return avec(new SuiviOcr.EnCours(attente.essais() + 1, maintenant));
    }

    /**
     * OCR_EN_COURS → OCR_TERMINE si la lecture a réussi ; sinon retour à SOUMIS si la cause est relançable
     * et qu'il reste des essais, ou OCR_ECHEC avec la dernière cause.
     */
    public Dossier enregistrerLecture(LectureOcr lecture, Instant maintenant, ReglesDeLecture regles) {
        SuiviOcr.EnCours enCours = enCours("enregistrer la lecture");
        return switch (lecture) {
            case LectureOcr.Reussie reussie ->
                    avec(new SuiviOcr.Terminee(enCours.essais(), enCours.debut(), maintenant, reussie.champs()));
            case LectureOcr.Echouee echouee -> echec(enCours, echouee.cause(), maintenant, regles);
        };
    }

    /**
     * Une lecture en cours depuis plus que le délai d'abandon (arrêt de l'application pendant la lecture)
     * est un échec {@link CauseEchecOcr#DELAI_DEPASSE} : relancée ou passée en OCR_ECHEC selon les essais restants.
     */
    public Dossier abandonner(Instant maintenant, ReglesDeLecture regles) {
        SuiviOcr.EnCours enCours = enCours("abandonner la lecture");
        if (Duration.between(enCours.debut(), maintenant).compareTo(regles.delaiAbandon()) <= 0) {
            throw refus("abandonner une lecture qui n'a pas dépassé le délai d'abandon");
        }
        return echec(enCours, CauseEchecOcr.DELAI_DEPASSE, maintenant, regles);
    }

    private Dossier echec(SuiviOcr.EnCours enCours, CauseEchecOcr cause, Instant maintenant, ReglesDeLecture regles) {
        if (cause.relancable() && enCours.essais() < regles.essaisMax()) {
            return avec(new SuiviOcr.EnAttente(enCours.essais(), maintenant.plus(regles.delaiEntreEssais())));
        }
        return avec(new SuiviOcr.EnEchec(enCours.essais(), enCours.debut(), maintenant, cause));
    }

    private SuiviOcr.EnCours enCours(String action) {
        if (ocr instanceof SuiviOcr.EnCours enCours) {
            return enCours;
        }
        throw refus(action);
    }

    private TransitionOcrRefusee refus(String action) {
        return new TransitionOcrRefusee(numero, action, statut());
    }

    private Dossier avec(SuiviOcr suivi) {
        return new Dossier(id, numero, soumisLe, identite, piece, suivi);
    }
}

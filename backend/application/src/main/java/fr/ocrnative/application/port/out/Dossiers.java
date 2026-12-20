package fr.ocrnative.application.port.out;

import fr.ocrnative.domain.dossier.Dossier;
import fr.ocrnative.domain.dossier.NumeroDossier;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Port de persistance des dossiers.
 */
public interface Dossiers {

    /**
     * Réserve le prochain numéro de l'année, unique même en accès concurrent.
     * Un numéro réservé par un dépôt qui échoue ensuite n'est pas réutilisé (trou accepté).
     */
    NumeroDossier prochainNumero(int annee);

    void enregistrer(Dossier dossier);

    Optional<Dossier> parNumero(NumeroDossier numero);

    /**
     * Réserve pour la lecture au plus {@code lot} dossiers SOUMIS dont la prochaine tentative est passée
     * ({@code <= maintenant}), les plus anciens d'abord (prochaine tentative, puis numéro), et les enregistre
     * tels que {@link Dossier#commencerLecture(Instant)} les donne : OCR_EN_COURS, un essai de plus, début à
     * {@code maintenant}. Un dossier réservé par un appel ne l'est par aucun autre, même concurrent.
     *
     * @return les dossiers réservés, déjà OCR_EN_COURS
     */
    List<Dossier> reserverPourLecture(Instant maintenant, int lot);

    /** Dossiers OCR_EN_COURS dont la lecture a commencé strictement avant {@code limite}. */
    List<Dossier> lecturesCommenceesAvant(Instant limite);

    /**
     * Enregistre l'issue d'une lecture ou d'un abandon (OCR_TERMINE avec les valeurs lues, OCR_ECHEC, ou retour
     * à SOUMIS pour une relance), <strong>seulement si le dossier est encore OCR_EN_COURS en base au même nombre
     * d'essais</strong> que {@code dossier}. Sinon rien n'est écrit : une réponse tardive (essai abandonné, puis
     * dossier relancé ou relu par un autre traitement) ne remplace jamais un état plus récent.
     *
     * @return vrai si l'issue a été enregistrée, faux si elle a été ignorée parce que l'essai a changé
     */
    boolean enregistrerIssueDeLecture(Dossier dossier);
}

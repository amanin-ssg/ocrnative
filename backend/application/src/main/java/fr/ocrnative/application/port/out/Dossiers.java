package fr.ocrnative.application.port.out;

import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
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
     * Enregistre l'issue d'une lecture ou d'un abandon (OCR_TERMINE avec les valeurs lues et la comparaison,
     * OCR_ECHEC, ou retour à SOUMIS pour une relance), <strong>seulement si le dossier est encore OCR_EN_COURS en
     * base au même nombre d'essais</strong> que {@code dossier}. Sinon rien n'est écrit : une réponse tardive (essai
     * abandonné, puis dossier relancé ou relu par un autre traitement) ne remplace jamais un état plus récent.
     * Le statut, les valeurs lues et la comparaison sont écrits ensemble ou pas du tout (#94).
     *
     * @param comparaison présente si et seulement si {@code dossier} est OCR_TERMINE
     * @return vrai si l'issue a été enregistrée, faux si elle a été ignorée parce que l'essai a changé
     * @throws IllegalArgumentException si la comparaison manque à un dossier OCR_TERMINE, ou accompagne un autre statut
     */
    boolean enregistrerIssueDeLecture(Dossier dossier, Optional<ComparaisonIdentite> comparaison);

    /**
     * Au plus {@code lot} dossiers OCR_TERMINE sans comparaison (lus avant la mise en service de #94),
     * les plus anciens d'abord.
     */
    List<Dossier> terminesSansComparaison(int lot);

    /**
     * Enregistre la comparaison d'un dossier rattrapé, seulement s'il est OCR_TERMINE et n'en a pas encore :
     * un rattrapage concurrent n'écrit rien.
     *
     * @return vrai si la comparaison a été enregistrée
     */
    boolean enregistrerComparaison(Dossier dossier, ComparaisonIdentite comparaison);

    /** Comparaison enregistrée d'un dossier, s'il en a une (#10, #11). */
    Optional<ComparaisonIdentite> comparaisonDe(NumeroDossier numero);
}

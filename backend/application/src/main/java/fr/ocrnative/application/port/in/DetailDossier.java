package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.saisie.Champ;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Détail d'un dossier pour la vue agent (#114) : la saisie et, si elle existe, la comparaison telle qu'elle a été
 * enregistrée (figée, #9), sans recalcul.
 *
 * @param deposeLe   jour du dépôt, à Paris
 * @param causeEchec présente si et seulement si le dossier est OCR_ECHEC
 * @param typePiece  type de la pièce déposée
 * @param nomDUsage  nom d'usage déclaré, normalisé ; facultatif et non comparé
 * @param saisies    les 6 champs comparés, dans l'ordre du formulaire, avec leur valeur normalisée à la saisie
 *                   (dates au format jj/mm/aaaa)
 * @param comparaison comparaison enregistrée : seulement pour un dossier OCR_TERMINE, et vide avant le rattrapage
 */
public record DetailDossier(NumeroDossier numero, LocalDate deposeLe, StatutDossier statut,
                            Optional<CauseEchecOcr> causeEchec, TypeDocument typePiece, Optional<String> nomDUsage,
                            List<ChampSaisi> saisies, Optional<ComparaisonIdentite> comparaison) {

    /** Valeur saisie d'un champ comparé. */
    public record ChampSaisi(Champ champ, String valeur) {
    }

    /** Nombre de champs en erreur, connu seulement si la comparaison est enregistrée. */
    public Optional<Integer> champsEnErreur() {
        return Optional.empty();
    }
}

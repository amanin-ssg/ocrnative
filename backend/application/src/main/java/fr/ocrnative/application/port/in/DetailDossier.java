package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.saisie.Champ;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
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
 * @param comparaison comparaison enregistrée : seulement pour un dossier OCR_TERMINE, et vide avant le rattrapage.
 *                    Chacun de ses champs garde la valeur saisie telle qu'elle a été comparée : quand la comparaison
 *                    existe, c'est cette valeur que l'agent voit (comparaison figée), et non celle de {@code saisies}.
 */
public record DetailDossier(NumeroDossier numero, LocalDate deposeLe, StatutDossier statut,
                            Optional<CauseEchecOcr> causeEchec, TypeDocument typePiece, Optional<String> nomDUsage,
                            List<ChampSaisi> saisies, Optional<ComparaisonIdentite> comparaison) {

    public DetailDossier {
        Objects.requireNonNull(numero, "numero");
        Objects.requireNonNull(deposeLe, "deposeLe");
        Objects.requireNonNull(statut, "statut");
        Objects.requireNonNull(causeEchec, "causeEchec");
        Objects.requireNonNull(typePiece, "typePiece");
        Objects.requireNonNull(nomDUsage, "nomDUsage");
        Objects.requireNonNull(comparaison, "comparaison");
        saisies = List.copyOf(saisies);
        if (!saisies.stream().map(ChampSaisi::champ).toList().equals(ComparaisonIdentite.CHAMPS_COMPARES)) {
            throw new IllegalArgumentException("Les saisies portent sur " + ComparaisonIdentite.CHAMPS_COMPARES
                    + ", dans cet ordre : " + saisies.stream().map(ChampSaisi::champ).toList());
        }
        if (causeEchec.isPresent() != (statut == StatutDossier.OCR_ECHEC)) {
            throw new IllegalArgumentException("Une cause d'échec accompagne un dossier OCR_ECHEC, et lui seul : "
                    + numero + " " + statut);
        }
        if (comparaison.isPresent() && statut != StatutDossier.OCR_TERMINE) {
            throw new IllegalArgumentException("Seul un dossier OCR_TERMINE a une comparaison : " + numero + " " + statut);
        }
    }

    /** Valeur saisie d'un champ comparé, normalisée à la saisie. */
    public record ChampSaisi(Champ champ, String valeur) {

        public ChampSaisi {
            Objects.requireNonNull(champ, "champ");
            Objects.requireNonNull(valeur, "valeur");
        }

        /** La valeur est une donnée personnelle : elle n'apparaît pas dans les journaux. */
        @Override
        public String toString() {
            return "ChampSaisi[" + champ + "]";
        }
    }

    /** Nombre de champs en erreur, connu seulement si la comparaison est enregistrée. */
    public Optional<Integer> champsEnErreur() {
        return comparaison.map(compare -> Math.toIntExact(compare.nombreDErreurs()));
    }

    /** Le nom d'usage et les valeurs sont des données personnelles : ils n'apparaissent pas dans les journaux. */
    @Override
    public String toString() {
        return "DetailDossier[" + numero + ", " + statut + causeEchec.map(cause -> ", " + cause).orElse("")
                + ", " + typePiece + champsEnErreur().map(erreurs -> ", " + erreurs + " champ(s) en erreur").orElse("")
                + "]";
    }
}

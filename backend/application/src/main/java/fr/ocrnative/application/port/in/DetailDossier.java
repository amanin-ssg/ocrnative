package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.decision.ValeurRetenue;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.dossier.TypeDocument;
import fr.ocrnative.domain.ocr.CauseEchecOcr;
import fr.ocrnative.domain.saisie.Champ;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Détail d'un dossier pour la vue agent (#114) : la saisie et, si elle existe, la comparaison telle qu'elle a été
 * enregistrée (figée, #9), sans recalcul.
 *
 * @param deposeLe   jour du dépôt, à Paris
 * @param causeEchec présente pour un dossier OCR_ECHEC, et gardée s'il est validé ensuite (VALIDE)
 * @param typePiece  type de la pièce déposée
 * @param nomDUsage  nom d'usage déclaré, normalisé ; facultatif et non comparé
 * @param saisies    les 6 champs comparés, dans l'ordre du formulaire, avec leur valeur normalisée à la saisie
 *                   (dates au format jj/mm/aaaa)
 * @param comparaison comparaison enregistrée : seulement pour un dossier OCR_TERMINE (vide avant le rattrapage) ou
 *                    validé après sa lecture (VALIDE).
 *                    Chacun de ses champs garde la valeur saisie telle qu'elle a été comparée : quand la comparaison
 *                    existe, c'est cette valeur que l'agent voit (comparaison figée), et non celle de {@code saisies}.
 * @param validation  décision enregistrée (#134) : présente si et seulement si le dossier est VALIDE. Un dossier VALIDE
 *                    garde soit sa comparaison (validé après lecture), soit sa cause d'échec (contrôle manuel).
 */
public record DetailDossier(NumeroDossier numero, LocalDate deposeLe, StatutDossier statut,
                            Optional<CauseEchecOcr> causeEchec, TypeDocument typePiece, Optional<String> nomDUsage,
                            List<ChampSaisi> saisies, Optional<ComparaisonIdentite> comparaison,
                            Optional<Validation> validation) {

    public DetailDossier {
        Objects.requireNonNull(numero, "numero");
        Objects.requireNonNull(deposeLe, "deposeLe");
        Objects.requireNonNull(statut, "statut");
        Objects.requireNonNull(causeEchec, "causeEchec");
        Objects.requireNonNull(typePiece, "typePiece");
        Objects.requireNonNull(nomDUsage, "nomDUsage");
        Objects.requireNonNull(comparaison, "comparaison");
        Objects.requireNonNull(validation, "validation");
        saisies = List.copyOf(saisies);
        if (!saisies.stream().map(ChampSaisi::champ).toList().equals(ComparaisonIdentite.CHAMPS_COMPARES)) {
            throw new IllegalArgumentException("Les saisies portent sur " + ComparaisonIdentite.CHAMPS_COMPARES
                    + ", dans cet ordre : " + saisies.stream().map(ChampSaisi::champ).toList());
        }
        boolean valide = statut == StatutDossier.VALIDE;
        if (statut == StatutDossier.OCR_ECHEC && causeEchec.isEmpty()
                || causeEchec.isPresent() && statut != StatutDossier.OCR_ECHEC && !valide) {
            throw new IllegalArgumentException("Une cause d'échec accompagne un dossier OCR_ECHEC, ou validé après "
                    + "son échec : " + numero + " " + statut);
        }
        if (comparaison.isPresent() && statut != StatutDossier.OCR_TERMINE && !valide) {
            throw new IllegalArgumentException("Seul un dossier lu a une comparaison : " + numero + " " + statut);
        }
        if (valide && comparaison.isPresent() == causeEchec.isPresent()) {
            throw new IllegalArgumentException("Un dossier validé l'est après sa lecture (comparaison) ou après son "
                    + "échec (cause), l'un ou l'autre : " + numero);
        }
        if (validation.isPresent() != valide) {
            throw new IllegalArgumentException("Une validation accompagne un dossier VALIDE, et lui seul : "
                    + numero + " " + statut);
        }
    }

    /** Dossier pas encore validé. */
    public DetailDossier(NumeroDossier numero, LocalDate deposeLe, StatutDossier statut,
                         Optional<CauseEchecOcr> causeEchec, TypeDocument typePiece, Optional<String> nomDUsage,
                         List<ChampSaisi> saisies, Optional<ComparaisonIdentite> comparaison) {
        this(numero, deposeLe, statut, causeEchec, typePiece, nomDUsage, saisies, comparaison, Optional.empty());
    }

    /**
     * Décision enregistrée par l'agent (#134).
     *
     * @param valeurs les 6 valeurs retenues, dans l'ordre du formulaire
     */
    public record Validation(Instant valideLe, List<ValeurRetenue> valeurs) {

        public Validation {
            Objects.requireNonNull(valideLe, "valideLe");
            valeurs = List.copyOf(valeurs);
            if (!valeurs.stream().map(ValeurRetenue::champ).toList().equals(ComparaisonIdentite.CHAMPS_COMPARES)) {
                throw new IllegalArgumentException("Les valeurs retenues portent sur " + ComparaisonIdentite.CHAMPS_COMPARES
                        + ", dans cet ordre : " + valeurs.stream().map(ValeurRetenue::champ).toList());
            }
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

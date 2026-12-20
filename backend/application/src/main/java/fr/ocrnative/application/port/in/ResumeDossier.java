package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.ocr.CauseEchecOcr;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

/**
 * Résumé d'un dossier pour la liste de l'agent (#103), sans aucune donnée d'identité.
 *
 * @param deposeLe       jour du dépôt, à Paris (sans heure)
 * @param champsEnErreur nombre de champs en erreur, de 0 à 6 : seulement pour un dossier OCR_TERMINE dont la
 *                       comparaison est enregistrée (#94) ; vide s'il est inconnu, jamais 0 par défaut
 * @param causeEchec     cause de l'échec : présente si et seulement si le dossier est OCR_ECHEC
 */
public record ResumeDossier(NumeroDossier numero, LocalDate deposeLe, StatutDossier statut,
                            Optional<Integer> champsEnErreur, Optional<CauseEchecOcr> causeEchec) {

    /** Nombre de champs comparés (#93). */
    private static final int CHAMPS_COMPARES = 6;

    public ResumeDossier {
        Objects.requireNonNull(numero, "numero");
        Objects.requireNonNull(deposeLe, "deposeLe");
        Objects.requireNonNull(statut, "statut");
        Objects.requireNonNull(champsEnErreur, "champsEnErreur");
        Objects.requireNonNull(causeEchec, "causeEchec");
        if (champsEnErreur.isPresent() && statut != StatutDossier.OCR_TERMINE) {
            throw new IllegalArgumentException("Seul un dossier OCR_TERMINE a des champs en erreur : " + numero + " " + statut);
        }
        if (champsEnErreur.filter(erreurs -> erreurs < 0 || erreurs > CHAMPS_COMPARES).isPresent()) {
            throw new IllegalArgumentException("Nombre de champs en erreur hors de 0 à 6 : " + champsEnErreur.get());
        }
        if (causeEchec.isPresent() != (statut == StatutDossier.OCR_ECHEC)) {
            throw new IllegalArgumentException("Une cause d'échec accompagne un dossier OCR_ECHEC, et lui seul : "
                    + numero + " " + statut);
        }
    }
}

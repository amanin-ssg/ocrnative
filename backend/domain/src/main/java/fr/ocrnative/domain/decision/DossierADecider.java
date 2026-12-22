package fr.ocrnative.domain.decision;

import fr.ocrnative.domain.comparaison.ComparaisonIdentite;
import fr.ocrnative.domain.dossier.NumeroDossier;
import fr.ocrnative.domain.dossier.StatutDossier;
import fr.ocrnative.domain.saisie.Champ;

import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;

/**
 * Ce que le domaine doit savoir d'un dossier pour juger la décision de l'agent (#133).
 *
 * @param soumisLe    jour du dépôt : référence des règles de date (précision BO E1)
 * @param saisies     les 6 valeurs saisies, normalisées, dates au format jj/mm/aaaa
 * @param comparaison comparaison figée (#9), seulement pour un dossier OCR_TERMINE
 */
public record DossierADecider(NumeroDossier numero, StatutDossier statut, LocalDate soumisLe,
                             Map<Champ, String> saisies, Optional<ComparaisonIdentite> comparaison) {
}

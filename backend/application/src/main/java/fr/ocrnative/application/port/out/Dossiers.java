package fr.ocrnative.application.port.out;

import fr.ocrnative.domain.dossier.Dossier;
import fr.ocrnative.domain.dossier.NumeroDossier;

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
}

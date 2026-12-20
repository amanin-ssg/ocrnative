package fr.ocrnative.domain.dossier;

import java.time.Duration;
import java.util.Objects;

/**
 * Paramètres du cycle de lecture, fournis par l'application.
 *
 * @param essaisMax        nombre maximal d'essais de lecture d'un dossier (au moins 1)
 * @param delaiEntreEssais attente avant de relancer une lecture qui a échoué pour une cause relançable (positive ou nulle)
 * @param delaiAbandon     durée au-delà de laquelle une lecture en cours est tenue pour perdue,
 *                         par exemple après un arrêt de l'application pendant la lecture (strictement positive)
 */
public record ReglesDeLecture(int essaisMax, Duration delaiEntreEssais, Duration delaiAbandon) {

    public ReglesDeLecture {
        Objects.requireNonNull(delaiEntreEssais, "delaiEntreEssais");
        Objects.requireNonNull(delaiAbandon, "delaiAbandon");
        if (essaisMax < 1) {
            throw new IllegalArgumentException("Le nombre maximal d'essais doit valoir au moins 1 : " + essaisMax);
        }
        if (delaiEntreEssais.isNegative()) {
            throw new IllegalArgumentException("Le délai entre deux essais ne peut pas être négatif : " + delaiEntreEssais);
        }
        if (!delaiAbandon.isPositive()) {
            throw new IllegalArgumentException("Le délai d'abandon doit être strictement positif : " + delaiAbandon);
        }
    }
}

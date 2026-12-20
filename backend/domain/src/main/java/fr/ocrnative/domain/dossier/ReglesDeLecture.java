package fr.ocrnative.domain.dossier;

import java.time.Duration;

/**
 * Paramètres du cycle de lecture, fournis par l'application.
 *
 * @param essaisMax        nombre maximal d'essais de lecture d'un dossier (au moins 1)
 * @param delaiEntreEssais attente avant de relancer une lecture qui a échoué pour une cause relançable
 * @param delaiAbandon     durée au-delà de laquelle une lecture en cours est tenue pour perdue (arrêt pendant la lecture)
 */
public record ReglesDeLecture(int essaisMax, Duration delaiEntreEssais, Duration delaiAbandon) {
}

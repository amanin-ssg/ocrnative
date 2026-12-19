package fr.ocrnative.domain.dossier;

import java.util.Objects;
import java.util.UUID;

/**
 * Identifiant technique du dossier (clé), distinct du numéro montré à l'usager.
 */
public record IdentifiantDossier(UUID valeur) {

    public IdentifiantDossier {
        Objects.requireNonNull(valeur, "valeur");
    }

    public static IdentifiantDossier nouveau() {
        return new IdentifiantDossier(UUID.randomUUID());
    }
}

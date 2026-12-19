package fr.ocrnative.domain.ocr;

import java.util.Objects;

/**
 * Les 6 champs comparés, tels que lus sur la carte. Le nom d'usage n'est pas lu (non comparé pour le POC).
 */
public record ChampsLus(ValeurLue nomDeNaissance, ValeurLue prenoms, ValeurLue dateDeNaissance,
                        ValeurLue lieuDeNaissance, ValeurLue numeroDocument, ValeurLue dateExpiration) {

    /** Un champ non trouvé vaut {@link ValeurLue.Absente}, jamais {@code null}. */
    public ChampsLus {
        Objects.requireNonNull(nomDeNaissance, "nomDeNaissance");
        Objects.requireNonNull(prenoms, "prenoms");
        Objects.requireNonNull(dateDeNaissance, "dateDeNaissance");
        Objects.requireNonNull(lieuDeNaissance, "lieuDeNaissance");
        Objects.requireNonNull(numeroDocument, "numeroDocument");
        Objects.requireNonNull(dateExpiration, "dateExpiration");
    }
}

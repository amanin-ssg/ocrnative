package fr.ocrnative.application.port.in;

import fr.ocrnative.domain.dossier.NumeroDossier;

import java.util.Objects;

/**
 * Comparaison d'un dossier lu, enregistrée avec sa lecture ou par rattrapage (#94). Seul le nombre de champs en
 * erreur est porté : aucune valeur saisie ou lue.
 */
public record ComparaisonEnregistree(NumeroDossier numero, long champsEnErreur) implements EvenementDeLecture {

    public ComparaisonEnregistree {
        Objects.requireNonNull(numero, "numero");
        if (champsEnErreur < 0) {
            throw new IllegalArgumentException("Nombre de champs en erreur négatif : " + champsEnErreur);
        }
    }
}

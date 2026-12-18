package fr.ocrnative.domain.identite;

import java.util.Objects;

/**
 * Valeur conservée sous deux formes : la saisie brute (trace de #12) et la valeur normalisée.
 */
abstract sealed class ValeurSaisie<B, V>
        permits NomDeNaissance, NomDUsage, Prenoms, LieuDeNaissance, NumeroDocument, DateDeNaissance, DateExpiration {

    private final B brute;
    private final V valeur;

    ValeurSaisie(B brute, V valeur) {
        this.brute = brute;
        this.valeur = Objects.requireNonNull(valeur, "valeur");
    }

    public B brute() {
        return brute;
    }

    public V valeur() {
        return valeur;
    }

    @Override
    public boolean equals(Object autre) {
        return autre != null && autre.getClass() == getClass()
                && Objects.equals(brute, ((ValeurSaisie<?, ?>) autre).brute)
                && valeur.equals(((ValeurSaisie<?, ?>) autre).valeur);
    }

    @Override
    public int hashCode() {
        return Objects.hash(getClass(), brute, valeur);
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "[" + valeur + "]";
    }
}

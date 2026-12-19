package fr.ocrnative.domain.identite;

/**
 * Prénoms, séparés par des virgules comme sur la carte.
 */
public final class Prenoms extends ValeurSaisie<String, String> {

    private Prenoms(String brute, String valeur) {
        super(brute, valeur);
    }

    /** Reconstitution par l'adaptateur de persistance, sans revalider : les valeurs ont été vérifiées au dépôt. */
    public static Prenoms reconstituer(String brute, String valeur) {
        throw new UnsupportedOperationException("à implémenter");
    }

    static Verification<Prenoms> depuis(String brute) {
        return Texte.verifier(brute, Texte.PRENOMS).puis(valeur -> Verification.conforme(new Prenoms(brute, valeur)));
    }
}

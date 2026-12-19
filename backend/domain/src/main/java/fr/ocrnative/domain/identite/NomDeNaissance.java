package fr.ocrnative.domain.identite;

/**
 * Nom de naissance : obligatoire, lettres, espaces, traits d'union et apostrophes.
 */
public final class NomDeNaissance extends ValeurSaisie<String, String> {

    private NomDeNaissance(String brute, String valeur) {
        super(brute, valeur);
    }

    /**
     * Reconstitution par l'adaptateur de persistance, sans revalider : les valeurs ont été vérifiées au dépôt.
     *
     * @apiNote réservé à la réhydratation de valeurs déjà validées ; toute nouvelle saisie passe par {@link IdentiteDeclaree#valider}.
     */
    public static NomDeNaissance reconstituer(String brute, String valeur) {
        return new NomDeNaissance(brute, valeur);
    }

    static Verification<NomDeNaissance> depuis(String brute) {
        return Texte.verifier(brute, Texte.NOM).puis(valeur -> Verification.conforme(new NomDeNaissance(brute, valeur)));
    }
}

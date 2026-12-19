package fr.ocrnative.domain.identite;

/**
 * Lieu de naissance, avec chiffres et parenthèses permis : « Lyon (69) ».
 */
public final class LieuDeNaissance extends ValeurSaisie<String, String> {

    private LieuDeNaissance(String brute, String valeur) {
        super(brute, valeur);
    }

    /**
     * Reconstitution par l'adaptateur de persistance, sans revalider : les valeurs ont été vérifiées au dépôt.
     *
     * @apiNote réservé à la réhydratation de valeurs déjà validées ; toute nouvelle saisie passe par {@link IdentiteDeclaree#valider}.
     */
    public static LieuDeNaissance reconstituer(String brute, String valeur) {
        return new LieuDeNaissance(brute, valeur);
    }

    static Verification<LieuDeNaissance> depuis(String brute) {
        return Texte.verifier(brute, Texte.LIEU).puis(valeur -> Verification.conforme(new LieuDeNaissance(brute, valeur)));
    }
}

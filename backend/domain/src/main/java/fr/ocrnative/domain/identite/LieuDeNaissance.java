package fr.ocrnative.domain.identite;

/**
 * Lieu de naissance, avec chiffres et parenthèses permis : « Lyon (69) ».
 */
public final class LieuDeNaissance extends ValeurSaisie<String, String> {

    private LieuDeNaissance(String brute, String valeur) {
        super(brute, valeur);
    }

    static Verification<LieuDeNaissance> depuis(String brute) {
        return Texte.verifier(brute, Texte.LIEU).puis(valeur -> Verification.conforme(new LieuDeNaissance(brute, valeur)));
    }
}

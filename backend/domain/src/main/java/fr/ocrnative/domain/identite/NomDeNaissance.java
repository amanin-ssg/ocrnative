package fr.ocrnative.domain.identite;

/**
 * Nom de naissance : obligatoire, lettres, espaces, traits d'union et apostrophes.
 */
public final class NomDeNaissance extends ValeurSaisie<String, String> {

    private NomDeNaissance(String brute, String valeur) {
        super(brute, valeur);
    }

    static Verification<NomDeNaissance> depuis(String brute) {
        return Texte.verifier(brute, Texte.NOM).puis(valeur -> Verification.conforme(new NomDeNaissance(brute, valeur)));
    }
}

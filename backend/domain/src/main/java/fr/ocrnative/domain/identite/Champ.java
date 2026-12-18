package fr.ocrnative.domain.identite;

/**
 * Champs de l'identité déclarée. La clé est le nom du champ partagé avec le front
 * et avec la table des règles (docs/regles-saisie-identite.csv).
 */
public enum Champ {
    NOM_DE_NAISSANCE("nomDeNaissance"),
    NOM_D_USAGE("nomDUsage"),
    PRENOMS("prenoms"),
    DATE_DE_NAISSANCE("dateDeNaissance"),
    LIEU_DE_NAISSANCE("lieuDeNaissance"),
    NUMERO_DOCUMENT("numeroDocument"),
    DATE_EXPIRATION("dateExpiration");

    private final String cle;

    Champ(String cle) {
        this.cle = cle;
    }

    public String cle() {
        return cle;
    }

    public static Champ depuisCle(String cle) {
        for (Champ champ : values()) {
            if (champ.cle.equals(cle)) {
                return champ;
            }
        }
        throw new IllegalArgumentException("Champ inconnu : " + cle);
    }
}

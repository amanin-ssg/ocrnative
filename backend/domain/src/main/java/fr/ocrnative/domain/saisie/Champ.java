package fr.ocrnative.domain.saisie;

/**
 * Champs du dossier : les 7 champs de l'identité déclarée, puis la pièce jointe, et l'attestation du contrôle
 * manuel de la décision de l'agent.
 * La clé est le nom du champ partagé avec le front et avec les tables des règles
 * (docs/regles-saisie-identite.csv, docs/regles-piece-jointe.csv).
 */
public enum Champ {
    NOM_DE_NAISSANCE("nomDeNaissance"),
    NOM_D_USAGE("nomDUsage"),
    PRENOMS("prenoms"),
    DATE_DE_NAISSANCE("dateDeNaissance"),
    LIEU_DE_NAISSANCE("lieuDeNaissance"),
    NUMERO_DOCUMENT("numeroDocument"),
    DATE_EXPIRATION("dateExpiration"),
    FICHIER("fichier"),
    /** Attestation du contrôle manuel par l'agent, après un échec de lecture (#133). */
    CONTROLE_MANUEL("controleManuelAtteste");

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

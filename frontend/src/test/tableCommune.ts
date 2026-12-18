import table from "../../../docs/regles-saisie-identite.csv?raw";

/** Ligne de la table unique des règles, partagée avec le domaine backend (US-5.5). */
export type LigneDeRegle = {
  champ: string;
  entree: string;
  code: string | undefined;
  dateDeNaissance: string | undefined;
};

/**
 * Lit docs/regles-saisie-identite.csv : séparateur « ; », première ligne d'en-tête, entrées
 * lues telles quelles (ni espaces retirés ni renormalisation, certaines lignes les testent).
 */
export function lireTableCommune(): LigneDeRegle[] {
  return table
    .split("\n")
    .slice(1)
    .filter((ligne) => ligne !== "")
    .map((ligne) => {
      const [champ = "", entree = "", code = "", dateDeNaissance = ""] = ligne.split(";");
      return {
        champ,
        entree,
        code: code === "" ? undefined : code,
        dateDeNaissance: dateDeNaissance === "" ? undefined : dateDeNaissance,
      };
    });
}

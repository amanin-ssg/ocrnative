/** Date saisie en trois champs, telle que tapée (aucune conversion à la saisie). */
export type DateSaisie = {
  jour: string;
  mois: string;
  annee: string;
};

/**
 * Identité saisie par l'usager, valeurs brutes. Les noms des champs sont ceux de la table
 * unique des règles (docs/regles-saisie-identite.csv) et des erreurs du domaine.
 */
export type SaisieIdentite = {
  nomDeNaissance: string;
  nomDUsage: string;
  prenoms: string;
  dateDeNaissance: DateSaisie;
  lieuDeNaissance: string;
  numeroDocument: string;
  dateExpiration: DateSaisie;
};

/** Champs saisis en un seul texte, dans l'ordre du formulaire. */
export const CHAMPS_TEXTE = [
  "nomDeNaissance",
  "nomDUsage",
  "prenoms",
  "lieuDeNaissance",
  "numeroDocument",
] as const;
export type ChampTexte = (typeof CHAMPS_TEXTE)[number];
export type ChampDate = "dateDeNaissance" | "dateExpiration";

/**
 * Libellé de chaque champ : seule source, pour le formulaire comme pour le récapitulatif des
 * erreurs (US-5.4). La mention « (facultatif) » s'ajoute au formulaire seulement.
 */
export const LIBELLES: Record<ChampTexte | ChampDate, string> = {
  nomDeNaissance: "Nom de naissance",
  nomDUsage: "Nom d'usage",
  prenoms: "Prénoms",
  dateDeNaissance: "Date de naissance",
  lieuDeNaissance: "Lieu de naissance",
  numeroDocument: "Numéro du document",
  dateExpiration: "Date d'expiration",
};

const dateVide: DateSaisie = { jour: "", mois: "", annee: "" };

/** Formulaire vierge : jamais pré-rempli, pas même par l'OCR. */
export const SAISIE_VIDE: SaisieIdentite = {
  nomDeNaissance: "",
  nomDUsage: "",
  prenoms: "",
  dateDeNaissance: dateVide,
  lieuDeNaissance: "",
  numeroDocument: "",
  dateExpiration: dateVide,
};

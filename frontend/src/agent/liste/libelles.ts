import type { CauseEchec, StatutDossier } from "../../shared/dossiers/ConsultationDossiers";

/** Nombre de champs comparés par dossier (#9). */
export const CHAMPS_COMPARES = 6;

export const LIBELLES_STATUT: Record<StatutDossier, string> = {
  SOUMIS: "En attente de lecture",
  OCR_EN_COURS: "Lecture en cours",
  OCR_TERMINE: "Lecture terminée",
  OCR_ECHEC: "Lecture en échec",
  VALIDE: "Validé",
};

/** Couleur DSFR du badge : le libellé porte toujours le sens, jamais la couleur seule. */
export const SEVERITE_STATUT: Record<StatutDossier, string> = {
  SOUMIS: "",
  OCR_EN_COURS: "fr-badge--info",
  OCR_TERMINE: "fr-badge--success",
  OCR_ECHEC: "fr-badge--error",
  VALIDE: "fr-badge--success",
};

export const LIBELLES_CAUSE: Record<CauseEchec, string> = {
  DOCUMENT_NON_RECONNU: "document non reconnu",
  FOURNISSEUR_INDISPONIBLE: "service de lecture indisponible",
  DELAI_DEPASSE: "délai de lecture dépassé",
  PIECE_INTROUVABLE: "pièce introuvable",
};

/** « 2026-12-19 » → « 19/12/2026 », sans passer par Date (aucun décalage de fuseau). */
export function formaterDateDeDepot(iso: string): string {
  const [annee, mois, jour] = iso.split("-");
  return `${jour ?? ""}/${mois ?? ""}/${annee ?? ""}`;
}

/** « 1 dossier », « 4 dossiers » (remarque du BO, 20/12). */
export function compterDossiers(nombre: number): string {
  return `${String(nombre)} dossier${nombre > 1 ? "s" : ""}`;
}

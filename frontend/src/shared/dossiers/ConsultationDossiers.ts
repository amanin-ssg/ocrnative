/**
 * Port par capacité : consultation de la liste des dossiers par l'agent (US-10.3). Les
 * composants n'en connaissent que cette interface, jamais `fetch`.
 */

export const STATUTS_DOSSIER = [
  "SOUMIS",
  "OCR_EN_COURS",
  "OCR_TERMINE",
  "OCR_ECHEC",
  "VALIDE",
] as const;

export type StatutDossier = (typeof STATUTS_DOSSIER)[number];

export function estStatutDossier(valeur: unknown): valeur is StatutDossier {
  return STATUTS_DOSSIER.includes(valeur as StatutDossier);
}

export const CAUSES_ECHEC = [
  "DOCUMENT_NON_RECONNU",
  "FOURNISSEUR_INDISPONIBLE",
  "DELAI_DEPASSE",
  "PIECE_INTROUVABLE",
] as const;

export type CauseEchec = (typeof CAUSES_ECHEC)[number];

export function estCauseEchec(valeur: unknown): valeur is CauseEchec {
  return CAUSES_ECHEC.includes(valeur as CauseEchec);
}

/** Résumé d'un dossier, sans aucune donnée d'identité : contrat de GET /api/agent/dossiers. */
export type ResumeDossier = {
  numero: string;
  /** Date de dépôt au format ISO (aaaa-mm-jj). */
  deposeLe: string;
  statut: StatutDossier;
  /** Nombre de champs en erreur, `null` sans comparaison ; un dossier validé garde le sien. */
  champsEnErreur: number | null;
  /** Cause de l'échec de lecture, `null` hors échec ; un dossier validé après échec la garde. */
  causeEchec: CauseEchec | null;
};

export type ResultatConsultation =
  /** Dossiers du plus récent au plus ancien. */
  | { issue: "liste"; dossiers: readonly ResumeDossier[] }
  /** Réseau coupé, erreur serveur ou réponse hors contrat : l'agent peut réessayer. */
  | { issue: "panne" };

export interface ConsultationDossiers {
  /**
   * Dossiers d'un statut, ou tous sans statut : le filtre est appliqué par le backend.
   * Ne rejette jamais : toute panne est traduite en `{ issue: "panne" }`.
   */
  lister(statut?: StatutDossier): Promise<ResultatConsultation>;
}

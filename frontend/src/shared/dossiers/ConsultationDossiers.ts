/**
 * Port par capacité : consultation de la liste des dossiers par l'agent (US-10.3). Les
 * composants n'en connaissent que cette interface, jamais `fetch`.
 */

export type StatutDossier = "SOUMIS" | "OCR_EN_COURS" | "OCR_TERMINE" | "OCR_ECHEC";

export type CauseEchec =
  | "DOCUMENT_NON_RECONNU"
  | "FOURNISSEUR_INDISPONIBLE"
  | "DELAI_DEPASSE"
  | "PIECE_INTROUVABLE";

/** Résumé d'un dossier, sans aucune donnée d'identité : contrat de GET /api/agent/dossiers. */
export type ResumeDossier = {
  numero: string;
  /** Date de dépôt au format ISO (aaaa-mm-jj). */
  deposeLe: string;
  statut: StatutDossier;
  /** Nombre de champs en erreur, `null` tant que le dossier n'est pas comparé. */
  champsEnErreur: number | null;
  /** Cause de l'échec de lecture, `null` hors échec. */
  causeEchec: CauseEchec | null;
};

export type ResultatConsultation =
  /** Dossiers du plus récent au plus ancien. */
  | { issue: "liste"; dossiers: readonly ResumeDossier[] }
  /** Réseau coupé, erreur serveur ou réponse hors contrat : l'agent peut réessayer. */
  | { issue: "panne" };

export interface ConsultationDossiers {
  /** Ne rejette jamais : toute panne est traduite en `{ issue: "panne" }`. */
  lister(): Promise<ResultatConsultation>;
}

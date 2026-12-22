import type { CauseEchec, StatutDossier } from "./ConsultationDossiers";

/**
 * Port par capacité : détail d'un dossier pour l'agent, avec sa comparaison figée (US-11.4).
 * Contrat : docs/contrat-detail-dossier.json (GET /api/agent/dossiers/{numero}).
 */

/** Champs comparés, dans l'ordre du formulaire (#9). */
export const CHAMPS_DU_DOSSIER = [
  "nomDeNaissance",
  "prenoms",
  "dateDeNaissance",
  "lieuDeNaissance",
  "numeroDocument",
  "dateExpiration",
] as const;

export type ChampDuDossier = (typeof CHAMPS_DU_DOSSIER)[number];

export const MOTIFS_ECART = [
  "VALEURS_DIFFERENTES",
  "NON_LU_ABSENT",
  "NON_LU_ILLISIBLE",
  "DATE_NON_INTERPRETABLE",
] as const;

export type MotifEcart = (typeof MOTIFS_ECART)[number];

export type Verdict = "CONFORME" | "EN_ERREUR";

export type TypePiece = "JPEG" | "PNG" | "PDF";

/** Origine de la valeur retenue par l'agent à la validation (#12). */
export const ORIGINES_VALEUR = ["SAISIE", "LECTURE", "CORRECTION"] as const;

export type OrigineValeur = (typeof ORIGINES_VALEUR)[number];

export type LigneDuDossier = {
  champ: ChampDuDossier;
  /** Valeur normalisée à la saisie ; dates au format jj/mm/aaaa. */
  valeurSaisie: string;
  /** Texte brut lu sur la carte ; `null` si non lu ou sans comparaison. */
  valeurLue: string | null;
  /** `null` sans comparaison. */
  verdict: Verdict | null;
  /** Motif d'un écart ; `null` si conforme ou sans comparaison. */
  motif: MotifEcart | null;
  /** Valeur retenue à la validation ; `null` tant que le dossier n'est pas validé (#12). */
  valeurRetenue: string | null;
  /** Origine de la valeur retenue ; `null` tant que le dossier n'est pas validé. */
  origine: OrigineValeur | null;
};

export type DetailDossier = {
  numero: string;
  /** Date de dépôt au format ISO (aaaa-mm-jj). */
  deposeLe: string;
  statut: StatutDossier;
  causeEchec: CauseEchec | null;
  typePiece: TypePiece;
  /** Nom d'usage déclaré, jamais comparé ; `null` s'il n'a pas été saisi. */
  nomDUsage: string | null;
  /** Vrai quand la comparaison est enregistrée (figée, #9). */
  comparee: boolean;
  champsEnErreur: number | null;
  /** Instant ISO de la validation ; `null` tant que le dossier n'est pas validé (#12). */
  valideLe: string | null;
  /** Les 6 champs, dans l'ordre du formulaire. */
  champs: readonly LigneDuDossier[];
};

export type ResultatDetail =
  | { issue: "detail"; dossier: DetailDossier }
  /** Numéro inconnu (404 DOSSIER_INCONNU). */
  | { issue: "inconnu" }
  /** Réseau coupé, erreur serveur ou réponse hors contrat : l'agent peut réessayer. */
  | { issue: "panne" };

export type ResultatDocument =
  /** Recto déposé, toujours une image (JPEG ou PNG ; un PDF est rendu en PNG par le backend). */
  | { issue: "document"; image: Blob }
  /** Pièce absente du stockage (404 PIECE_INTROUVABLE) : définitif, rien à réessayer. */
  | { issue: "introuvable" }
  /** Réseau coupé, erreur serveur ou réponse hors contrat : l'agent peut réessayer. */
  | { issue: "panne" };

export interface ConsultationDossier {
  /** Ne rejette jamais : toute panne est traduite en `{ issue: "panne" }`. */
  consulter(numero: string): Promise<ResultatDetail>;
  /** Recto déposé pour ce dossier. Ne rejette jamais. */
  document(numero: string): Promise<ResultatDocument>;
}

import type { DateSaisie } from "../identite/saisieIdentite";
import type { ChampDuDossier, DetailDossier, OrigineValeur } from "./ConsultationDossier";

/**
 * Port par capacité : validation d'un dossier par l'agent (US-12.5).
 * Contrat : docs/contrat-validation-dossier.json (POST /api/agent/dossiers/{numero}/validation).
 */

/** Valeur retenue pour un champ ; la correction n'accompagne que `CORRECTION`. */
export type ChampRetenu = {
  champ: ChampDuDossier;
  retenue: OrigineValeur;
  correction?: string | DateSaisie;
};

export type DemandeDeValidation = {
  /** Champs tranchés ; un champ omis garde la saisie de l'usager. */
  champs: readonly ChampRetenu[];
  /** Case « J'ai contrôlé ces informations… », exigée après un échec de lecture. */
  controleManuelAtteste: boolean;
};

/** Erreur par champ du backend (400) : codes de la table commune ou de la décision. */
export type ErreurDeValidation = { champ: string; code: string };

export type ResultatValidation =
  /** Dossier validé, tel que le renvoie le backend (statut VALIDE, valeurs retenues). */
  | { issue: "valide"; dossier: DetailDossier }
  /** 400 : la décision enfreint une règle ; rien n'est enregistré. */
  | { issue: "refusee"; erreurs: readonly ErreurDeValidation[] }
  /** 409 DOSSIER_DEJA_VALIDE : validé entre-temps (autre onglet). */
  | { issue: "dejaValide" }
  /** 409 DOSSIER_NON_VALIDABLE : le statut ne permet plus de valider. */
  | { issue: "nonValidable" }
  /** 404 DOSSIER_INCONNU. */
  | { issue: "inconnu" }
  /** Réseau coupé, erreur serveur ou réponse hors contrat : la décision est conservée. */
  | { issue: "panne" };

export interface ValidationDossier {
  /** Ne rejette jamais : toute panne est traduite en `{ issue: "panne" }`. */
  valider(numero: string, demande: DemandeDeValidation): Promise<ResultatValidation>;
}

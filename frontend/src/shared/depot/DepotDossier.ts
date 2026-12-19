/**
 * Port par capacité : dépôt d'un dossier (identité et recto de la carte) auprès du backend
 * (US-6.5). Les composants n'en connaissent que cette interface, jamais `fetch`.
 */

/** Date telle que saisie, en trois parties. */
export type DateDeposee = { jour: string; mois: string; annee: string };

/** Identité déposée, valeurs brutes de la saisie : contrat de la partie `identite` de l'API. */
export type IdentiteDeposee = {
  nomDeNaissance: string;
  nomDUsage: string;
  prenoms: string;
  dateDeNaissance: DateDeposee;
  lieuDeNaissance: string;
  numeroDocument: string;
  dateExpiration: DateDeposee;
};

/** Erreur renvoyée par le backend : un champ de l'identité, ou « fichier ». */
export type ErreurDepot = { champ: string; code: string };

export type ResultatDepot =
  | { issue: "depose"; numero: string }
  | { issue: "refuse"; erreurs: readonly ErreurDepot[] }
  /** Réseau coupé, erreur serveur ou réponse hors contrat : l'usager peut réessayer. */
  | { issue: "panne" };

export interface DepotDossier {
  /** Ne rejette jamais : toute panne est traduite en `{ issue: "panne" }`. */
  deposer(identite: IdentiteDeposee, fichier: File): Promise<ResultatDepot>;
}

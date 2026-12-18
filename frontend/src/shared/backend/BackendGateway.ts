/**
 * Port : seule porte d'entrée de l'interface vers le backend.
 * Les composants n'en connaissent que cette interface, jamais `fetch`.
 */

/**
 * État du service vu de l'interface.
 * - `disponible` : le backend et sa base répondent ;
 * - `indisponible` : le backend répond, mais signale une panne ou une erreur ;
 * - `injoignable` : aucune réponse (réseau coupé, backend arrêté).
 */
export type EtatService = "disponible" | "indisponible" | "injoignable";

export interface BackendGateway {
  /** Ne rejette jamais : toute panne est traduite en `EtatService`. */
  etatDuService(): Promise<EtatService>;
}

import { createContext } from "react";
import type { SaisieIdentite } from "../../shared/identite/saisieIdentite";
import type { ErreursSaisie } from "../../shared/identite/validation/validerSaisie";

/** État du parcours usager, partagé par ses deux étapes (en mémoire seulement). */
export type ParcoursUsager = {
  saisie: SaisieIdentite;
  modifierSaisie: (saisie: SaisieIdentite) => void;
  /** Saisie validée à l'étape 1 ; `undefined` tant qu'elle ne l'est pas ou après modification. */
  saisieValidee: SaisieIdentite | undefined;
  valider: (saisie: SaisieIdentite) => void;
  /** Erreurs d'identité refusées par le serveur, à afficher au retour à l'étape 1 (US-6.5). */
  erreursRenvoyees: ErreursSaisie | undefined;
  renvoyerErreurs: (erreurs: ErreursSaisie | undefined) => void;
  /** Numéro du dossier déposé ; le parcours est alors terminé et la saisie effacée. */
  numeroDepose: string | undefined;
  terminer: (numero: string) => void;
};

export const ParcoursUsagerContext = createContext<ParcoursUsager | null>(null);

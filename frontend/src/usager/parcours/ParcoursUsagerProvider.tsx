import { useState, type ReactNode } from "react";
import { SAISIE_VIDE, type SaisieIdentite } from "../saisie/saisieIdentite";
import { ParcoursUsagerContext } from "./parcoursUsagerContext";

/**
 * Garde la saisie d'une étape à l'autre, dans l'état React : ni localStorage ni sessionStorage,
 * aucune donnée personnelle ne reste dans le navigateur ; un rechargement la perd (arbitrage du
 * business owner pour le POC).
 */
export function ParcoursUsagerProvider({ children }: { children: ReactNode }) {
  const [saisie, setSaisie] = useState<SaisieIdentite>(SAISIE_VIDE);
  const [saisieValidee, setSaisieValidee] = useState<SaisieIdentite | undefined>(undefined);

  const modifierSaisie = (nouvelle: SaisieIdentite) => {
    setSaisie(nouvelle);
    setSaisieValidee(undefined);
  };

  return (
    <ParcoursUsagerContext
      value={{ saisie, modifierSaisie, saisieValidee, valider: setSaisieValidee }}
    >
      {children}
    </ParcoursUsagerContext>
  );
}

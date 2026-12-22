import { useState, type ReactNode } from "react";
import { SAISIE_VIDE, type SaisieIdentite } from "../../shared/identite/saisieIdentite";
import type { ErreursSaisie } from "../../shared/identite/validation/validerSaisie";
import { ParcoursUsagerContext } from "./parcoursUsagerContext";

/**
 * Garde la saisie d'une étape à l'autre, dans l'état React : ni localStorage ni sessionStorage,
 * aucune donnée personnelle ne reste dans le navigateur ; un rechargement la perd (arbitrage du
 * business owner pour le POC). Une fois le dossier déposé, la saisie est effacée : seul reste son
 * numéro, pour la page de confirmation.
 */
export function ParcoursUsagerProvider({ children }: { children: ReactNode }) {
  const [saisie, setSaisie] = useState<SaisieIdentite>(SAISIE_VIDE);
  const [saisieValidee, setSaisieValidee] = useState<SaisieIdentite | undefined>(undefined);
  const [erreursRenvoyees, renvoyerErreurs] = useState<ErreursSaisie | undefined>(undefined);
  const [numeroDepose, setNumeroDepose] = useState<string | undefined>(undefined);

  const modifierSaisie = (nouvelle: SaisieIdentite) => {
    setSaisie(nouvelle);
    setSaisieValidee(undefined);
    setNumeroDepose(undefined);
  };

  const terminer = (numero: string) => {
    setSaisie(SAISIE_VIDE);
    setSaisieValidee(undefined);
    renvoyerErreurs(undefined);
    setNumeroDepose(numero);
  };

  return (
    <ParcoursUsagerContext
      value={{
        saisie,
        modifierSaisie,
        saisieValidee,
        valider: setSaisieValidee,
        erreursRenvoyees,
        renvoyerErreurs,
        numeroDepose,
        terminer,
      }}
    >
      {children}
    </ParcoursUsagerContext>
  );
}

import type { ErreurDepot } from "../../shared/depot/DepotDossier";
import { aUnMessage } from "../../shared/identite/validation/messages";
import {
  CHAMPS_DANS_L_ORDRE,
  type Champ,
  type ErreursSaisie,
} from "../../shared/identite/validation/validerSaisie";
import { estCodeFichier, type CodeFichier } from "./reglesFichier";

/** Refus du serveur, réparti entre le champ fichier et les champs de l'identité. */
export type RefusInterprete = { fichier?: CodeFichier; identite: ErreursSaisie };

const estChamp = (champ: string): champ is Champ =>
  (CHAMPS_DANS_L_ORDRE as readonly string[]).includes(champ);

/**
 * Traduit les erreurs du serveur en erreurs affichables. Renvoie `undefined` si l'une d'elles
 * est inconnue du front (champ ou code), ou si la liste est vide : l'usager ne pourrait pas
 * corriger, c'est une panne.
 */
export function interpreterRefus(erreurs: readonly ErreurDepot[]): RefusInterprete | undefined {
  if (erreurs.length === 0) return undefined;
  const refus: RefusInterprete = { identite: {} };
  for (const { champ, code } of erreurs) {
    if (champ === "fichier" && estCodeFichier(code)) {
      refus.fichier ??= code;
    } else if (estChamp(champ) && aUnMessage(champ, code)) {
      refus.identite[champ] ??= code;
    } else {
      // Écart de contrat entre front et back : visible des développeurs, panne pour l'usager.
      console.error(`Refus du serveur inconnu du front : ${champ} / ${code}`);
      return undefined;
    }
  }
  return refus;
}

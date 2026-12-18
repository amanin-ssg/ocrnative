import type { ChampDate, ChampTexte, SaisieIdentite } from "../saisieIdentite";
import type { CodeErreur } from "./codes";
import { validerChampTexte } from "./validationTexte";

export type Champ = ChampTexte | ChampDate;

/** Erreurs de la saisie, au plus une par champ. */
export type ErreursSaisie = Partial<Record<Champ, CodeErreur>>;

/** Champs dans l'ordre du formulaire, qui est aussi celui du récapitulatif (US-5.4). */
export const CHAMPS_DANS_L_ORDRE: readonly Champ[] = [
  "nomDeNaissance",
  "nomDUsage",
  "prenoms",
  "dateDeNaissance",
  "lieuDeNaissance",
  "numeroDocument",
  "dateExpiration",
];

const CHAMPS_TEXTE: readonly ChampTexte[] = [
  "nomDeNaissance",
  "nomDUsage",
  "prenoms",
  "lieuDeNaissance",
  "numeroDocument",
];

/** Valide un champ seul (revalidation à la saisie d'un champ en erreur). */
export function validerChamp(saisie: SaisieIdentite, champ: Champ): CodeErreur | undefined {
  if (champ === "dateDeNaissance" || champ === "dateExpiration") return undefined;
  return validerChampTexte(champ, saisie[champ]);
}

/** Valide toute la saisie : chaque champ en erreur avec son premier code. */
export function validerSaisie(saisie: SaisieIdentite): ErreursSaisie {
  const erreurs: ErreursSaisie = {};
  for (const champ of CHAMPS_TEXTE) {
    const code = validerChamp(saisie, champ);
    if (code !== undefined) erreurs[champ] = code;
  }
  return erreurs;
}

import {
  CHAMPS_TEXTE,
  type ChampDate,
  type ChampTexte,
  type SaisieIdentite,
} from "../saisieIdentite";
import type { CodeErreur } from "./codes";
import type { DateCalendaire } from "../../../shared/horloge/Horloge";
import { validerDateExpiration, validerDateNaissance } from "./validationDate";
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

/** Valide un champ seul (revalidation à la saisie d'un champ en erreur). */
export function validerChamp(
  saisie: SaisieIdentite,
  champ: Champ,
  aujourdhui: DateCalendaire,
): CodeErreur | undefined {
  if (champ === "dateDeNaissance") return validerDateNaissance(saisie.dateDeNaissance, aujourdhui);
  if (champ === "dateExpiration") {
    return validerDateExpiration(saisie.dateExpiration, saisie.dateDeNaissance, aujourdhui);
  }
  return validerChampTexte(champ, saisie[champ]);
}

/** Valide toute la saisie : chaque champ en erreur avec son premier code. */
export function validerSaisie(saisie: SaisieIdentite, aujourdhui: DateCalendaire): ErreursSaisie {
  const erreurs: ErreursSaisie = {};
  for (const champ of CHAMPS_DANS_L_ORDRE) {
    const code = validerChamp(saisie, champ, aujourdhui);
    if (code !== undefined) erreurs[champ] = code;
  }
  return erreurs;
}

import type { ChampTexte } from "../saisieIdentite";
import type { CodeErreur } from "./codes";

export function normaliserTexte(_brut: string): string {
  throw new Error("à écrire");
}

export function normaliserNumeroDocument(_brut: string): string {
  throw new Error("à écrire");
}

export function validerChampTexte(_champ: ChampTexte, _valeur: string): CodeErreur | undefined {
  throw new Error("à écrire");
}

import type { ChampTexte } from "../saisieIdentite";
import type { CodeErreur } from "./codes";

const LONGUEUR_MAXIMALE = 100;

/** Lettres (accentuées comprises), espace, trait d'union, apostrophes droite et typographique. */
const BASE = String.raw`\p{L} '’\-`;
const CARACTERES_AUTORISES: Record<Exclude<ChampTexte, "numeroDocument">, RegExp> = {
  nomDeNaissance: new RegExp(`^[${BASE}]+$`, "u"),
  nomDUsage: new RegExp(`^[${BASE}]+$`, "u"),
  prenoms: new RegExp(`^[${BASE},]+$`, "u"),
  lieuDeNaissance: new RegExp(`^[${BASE}0-9()]+$`, "u"),
};
const NUMERO_DOCUMENT = /^[A-Z0-9]{9}$/;

/** Espaces de début et de fin retirés, espaces multiples réduits à un seul. */
export function normaliserTexte(brut: string): string {
  return brut.trim().replace(/\s+/g, " ");
}

/** Majuscules, tous les espaces retirés : « ab12 cd345 » devient « AB12CD345 ». */
export function normaliserNumeroDocument(brut: string): string {
  return brut.replace(/\s+/g, "").toUpperCase();
}

/**
 * Premier code d'erreur du champ, dans l'ordre de la table unique des règles
 * (OBLIGATOIRE, puis format), ou `undefined` si la valeur est valide.
 */
export function validerChampTexte(champ: ChampTexte, valeur: string): CodeErreur | undefined {
  if (champ === "numeroDocument") {
    const numero = normaliserNumeroDocument(valeur);
    if (numero === "") return "OBLIGATOIRE";
    return NUMERO_DOCUMENT.test(numero) ? undefined : "FORMAT_NUMERO_DOCUMENT";
  }
  const texte = normaliserTexte(valeur);
  if (texte === "") return champ === "nomDUsage" ? undefined : "OBLIGATOIRE";
  if (!CARACTERES_AUTORISES[champ].test(texte)) return "CARACTERES_INTERDITS";
  if (texte.length > LONGUEUR_MAXIMALE) return "TROP_LONG";
  return undefined;
}

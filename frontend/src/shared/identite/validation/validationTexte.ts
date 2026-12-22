import type { ChampTexte } from "../saisieIdentite";
import type { CodeErreur } from "./codes";

const LONGUEUR_MAXIMALE = 100;

/**
 * Lettres latines, accentuées comprises (Latin-1 et Latin étendu A, sans × ni ÷) : la même
 * classe explicite que le domaine (Texte.LETTRE, #49). \p{L} laisserait passer le cyrillique ou
 * le grec, et \p{Script=Latin} les lettres pleine chasse, les chiffres romains ou les ligatures.
 */
const LETTRE = String.raw`A-Za-z\u00C0-\u00D6\u00D8-\u00F6\u00F8-\u017F`;
/** Lettres, espace, trait d'union, apostrophes droite et typographique. */
const BASE = String.raw`${LETTRE} '’\-`;
/** Au moins une lettre : « - » ou « (69) » seuls sont refusés. */
const motif = (autorises: string) => new RegExp(`^(?=.*[${LETTRE}])[${autorises}]+$`, "u");
const CARACTERES_AUTORISES: Record<Exclude<ChampTexte, "numeroDocument">, RegExp> = {
  nomDeNaissance: motif(BASE),
  nomDUsage: motif(BASE),
  prenoms: motif(`${BASE},`),
  lieuDeNaissance: motif(`${BASE}0-9()`),
};
const NUMERO_DOCUMENT = /^[A-Z0-9]{9}$/;

/**
 * Espaces au sens Unicode (White_Space), comme le `\s` Java en UNICODE_CHARACTER_CLASS : ni le
 * `\s` ni le `trim()` de JavaScript, qui comptent aussi U+FEFF (BOM) parmi les espaces.
 */
const ESPACES = /\p{White_Space}+/gu;

/**
 * Forme NFC (un accent saisi en caractère combinant devient la lettre accentuée), puis espaces
 * réduits à un seul et retirés en début et en fin.
 */
export function normaliserTexte(brut: string): string {
  return brut.normalize("NFC").replace(ESPACES, " ").replace(/^ | $/g, "");
}

/** Majuscules, tous les espaces retirés : « ab12 cd345 » devient « AB12CD345 ». */
export function normaliserNumeroDocument(brut: string): string {
  return brut.normalize("NFC").replace(ESPACES, "").toUpperCase();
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

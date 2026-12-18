import type { ChampDate, ChampTexte } from "../saisieIdentite";
import type { CodeErreur } from "./codes";

type Champ = ChampTexte | ChampDate;

/** Message « Saisissez … » de chaque champ obligatoire. */
const OBLIGATOIRE: Record<Champ, string> = {
  nomDeNaissance: "Saisissez votre nom de naissance",
  nomDUsage: "Saisissez votre nom d'usage",
  prenoms: "Saisissez vos prénoms",
  lieuDeNaissance: "Saisissez votre lieu de naissance",
  numeroDocument: "Saisissez le numéro du document",
  dateDeNaissance: "Saisissez la date de naissance",
  dateExpiration: "Saisissez la date d'expiration",
};

const NOM_INTERDIT =
  "Le nom ne peut contenir que des lettres, espaces, traits d'union et apostrophes";
const CARACTERES_INTERDITS: Partial<Record<Champ, string>> = {
  nomDeNaissance: NOM_INTERDIT,
  nomDUsage: NOM_INTERDIT,
  prenoms:
    "Les prénoms ne peuvent contenir que des lettres, espaces, virgules, traits d'union et apostrophes",
  lieuDeNaissance:
    "Le lieu ne peut contenir que des lettres, chiffres, espaces, traits d'union, apostrophes et parenthèses",
};

const AUTRES: Partial<Record<CodeErreur, string>> = {
  TROP_LONG: "100 caractères au maximum",
  FORMAT_NUMERO_DOCUMENT:
    "Le numéro du document comporte 9 lettres ou chiffres, par exemple AB12CD345",
};

/**
 * Message affiché sous le champ : il dit comment corriger (RGAA 11.11). Seule source des
 * textes d'erreur, reprise telle quelle par le récapitulatif (US-5.4).
 */
export function messageErreur(champ: Champ, code: CodeErreur): string {
  const message =
    code === "OBLIGATOIRE"
      ? OBLIGATOIRE[champ]
      : code === "CARACTERES_INTERDITS"
        ? CARACTERES_INTERDITS[champ]
        : AUTRES[code];
  if (message === undefined) throw new Error(`Aucun message pour ${champ} / ${code}`);
  return message;
}

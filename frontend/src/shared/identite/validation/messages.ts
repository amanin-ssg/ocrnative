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
  "Le nom ne peut contenir que des lettres de l'alphabet latin, espaces, traits d'union et apostrophes";
const CARACTERES_INTERDITS: Partial<Record<Champ, string>> = {
  nomDeNaissance: NOM_INTERDIT,
  nomDUsage: NOM_INTERDIT,
  prenoms:
    "Les prénoms ne peuvent contenir que des lettres de l'alphabet latin, espaces, virgules, traits d'union et apostrophes",
  lieuDeNaissance:
    "Le lieu ne peut contenir que des lettres de l'alphabet latin, chiffres, espaces, traits d'union, apostrophes et parenthèses",
};

/** Messages qui dépendent du champ, ou texte unique pour tous les champs. */
const MESSAGES: Record<CodeErreur, string | Partial<Record<Champ, string>>> = {
  OBLIGATOIRE,
  CARACTERES_INTERDITS,
  TROP_LONG: "100 caractères au maximum",
  FORMAT_NUMERO_DOCUMENT:
    "Le numéro du document comporte 9 lettres ou chiffres, par exemple AB12CD345",
  DATE_MAL_FORMEE:
    "La date doit comporter un jour, un mois et une année en chiffres, par exemple 14 07 1990",
  DATE_INEXISTANTE: "Cette date n'existe pas",
  DATE_NAISSANCE_FUTURE: "La date de naissance doit être dans le passé",
  AGE_MAXIMAL_DEPASSE: "Vérifiez l'année de naissance",
  DOCUMENT_EXPIRE:
    "Votre carte est expirée : la date d'expiration doit être aujourd'hui ou plus tard",
  EXPIRATION_TROP_LOINTAINE:
    "Vérifiez la date d'expiration : une carte d'identité est valable 10 ans au plus",
  EXPIRATION_AVANT_NAISSANCE: "La date d'expiration doit être après la date de naissance",
};

/**
 * Message affiché sous le champ : il dit comment corriger (RGAA 11.11). Seule source des
 * textes d'erreur, reprise telle quelle par le récapitulatif (US-5.4).
 */
export function messageErreur(champ: Champ, code: CodeErreur): string {
  const messages = MESSAGES[code];
  const message = typeof messages === "string" ? messages : messages[champ];
  if (message === undefined) throw new Error(`Aucun message pour ${champ} / ${code}`);
  return message;
}

/** Le couple (champ, code) renvoyé par le serveur a-t-il un message côté front ? */
export function aUnMessage(champ: Champ, code: string): code is CodeErreur {
  if (!Object.hasOwn(MESSAGES, code)) return false;
  const messages = MESSAGES[code as CodeErreur];
  return typeof messages === "string" || messages[champ] !== undefined;
}

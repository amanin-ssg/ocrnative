import { describe, expect, it } from "vitest";
import type { DateCalendaire } from "../../../shared/horloge/Horloge";
import type { DateSaisie } from "../saisieIdentite";
import { messageErreur } from "./messages";
import { partiesEnErreur, validerDateExpiration, validerDateNaissance } from "./validationDate";

const AUJOURDHUI: DateCalendaire = { annee: 2026, mois: 12, jour: 18 };

function date(texte: string): DateSaisie {
  const [jour = "", mois = "", annee = ""] = texte.split("/");
  return { jour, mois, annee };
}

describe("Date de naissance (US-5.3), aujourd'hui 18/12/2026", () => {
  it.each([
    ["14/07/1990", undefined],
    ["1/7/1990", undefined],
    [" 14 / 07 / 1990 ", undefined],
    ["1 4/07/1990", "DATE_MAL_FORMEE"],
    ["14/07/19 90", "DATE_MAL_FORMEE"],
    ["//", "OBLIGATOIRE"],
    ["14/07/", "OBLIGATOIRE"],
    ["aa//1990", "OBLIGATOIRE"],
    ["14/07/90", "DATE_MAL_FORMEE"],
    ["14/07/19900", "DATE_MAL_FORMEE"],
    ["1a/07/1990", "DATE_MAL_FORMEE"],
    ["014/07/1990", "DATE_MAL_FORMEE"],
    ["31/02/1990", "DATE_INEXISTANTE"],
    ["29/02/2023", "DATE_INEXISTANTE"],
    ["29/02/2024", undefined],
    ["29/02/2000", undefined],
    ["29/02/1900", "DATE_INEXISTANTE"],
    ["00/01/1990", "DATE_INEXISTANTE"],
    ["01/13/1990", "DATE_INEXISTANTE"],
    ["31/04/1990", "DATE_INEXISTANTE"],
    ["18/12/2026", "DATE_NAISSANCE_FUTURE"],
    ["19/12/2026", "DATE_NAISSANCE_FUTURE"],
    ["17/12/2026", undefined],
    ["18/12/1906", undefined],
    ["17/12/1906", "AGE_MAXIMAL_DEPASSE"],
    ["01/01/1900", "AGE_MAXIMAL_DEPASSE"],
  ])("« %s » → %s", (saisie, code) => {
    expect(validerDateNaissance(date(saisie), AUJOURDHUI)).toBe(code);
  });
});

describe("Date d'expiration (US-5.3), aujourd'hui 18/12/2026", () => {
  it.each([
    ["03/05/2033", "14/07/1990", undefined],
    ["18/12/2026", "14/07/1990", undefined],
    ["17/12/2026", "14/07/1990", "DOCUMENT_EXPIRE"],
    ["//", "14/07/1990", "OBLIGATOIRE"],
    ["18/12/", "14/07/1990", "OBLIGATOIRE"],
    ["31/06/2030", "14/07/1990", "DATE_INEXISTANTE"],
    ["01/01/2030", "01/01/2030", "EXPIRATION_AVANT_NAISSANCE"],
    ["01/01/2030", "02/01/2030", "EXPIRATION_AVANT_NAISSANCE"],
    ["17/12/2026", "01/01/2030", "DOCUMENT_EXPIRE"],
    ["01/01/2030", "31/02/2030", undefined],
    ["01/01/2030", "//", undefined],
    ["18/12/2036", "14/07/1990", undefined],
    ["19/12/2036", "14/07/1990", "EXPIRATION_TROP_LOINTAINE"],
    ["01/01/2099", "01/01/2100", "EXPIRATION_TROP_LOINTAINE"],
  ])("« %s » née le « %s » → %s", (saisie, naissance, code) => {
    expect(validerDateExpiration(date(saisie), date(naissance), AUJOURDHUI)).toBe(code);
  });
});

describe("Champs à marquer invalides dans le groupe", () => {
  it.each([
    ["14/07/", "OBLIGATOIRE", ["annee"]],
    ["//", "OBLIGATOIRE", ["jour", "mois", "annee"]],
    ["14/07/90", "DATE_MAL_FORMEE", ["annee"]],
    ["1a/07/1990", "DATE_MAL_FORMEE", ["jour"]],
    ["31/02/1990", "DATE_INEXISTANTE", ["jour", "mois", "annee"]],
    ["18/12/2026", "DATE_NAISSANCE_FUTURE", ["jour", "mois", "annee"]],
  ] as const)("« %s » (%s) → %j", (saisie, code, parties) => {
    expect(partiesEnErreur(date(saisie), code)).toEqual(parties);
  });
});

describe("Messages des dates (US-5.3)", () => {
  it.each([
    ["dateDeNaissance", "OBLIGATOIRE", "Saisissez la date de naissance"],
    ["dateExpiration", "OBLIGATOIRE", "Saisissez la date d'expiration"],
    [
      "dateDeNaissance",
      "DATE_MAL_FORMEE",
      "La date doit comporter un jour, un mois et une année en chiffres, par exemple 14 07 1990",
    ],
    ["dateExpiration", "DATE_INEXISTANTE", "Cette date n'existe pas"],
    ["dateDeNaissance", "DATE_NAISSANCE_FUTURE", "La date de naissance doit être dans le passé"],
    ["dateDeNaissance", "AGE_MAXIMAL_DEPASSE", "Vérifiez l'année de naissance"],
    [
      "dateExpiration",
      "DOCUMENT_EXPIRE",
      "Votre carte est expirée : la date d'expiration doit être aujourd'hui ou plus tard",
    ],
    [
      "dateExpiration",
      "EXPIRATION_AVANT_NAISSANCE",
      "La date d'expiration doit être après la date de naissance",
    ],
    [
      "dateExpiration",
      "EXPIRATION_TROP_LOINTAINE",
      "Vérifiez la date d'expiration : une carte d'identité est valable 10 ans au plus",
    ],
  ] as const)("%s %s : « %s »", (champ, code, message) => {
    expect(messageErreur(champ, code)).toBe(message);
  });
});

import { describe, expect, it } from "vitest";
import { normaliserNumeroDocument, normaliserTexte, validerChampTexte } from "./validationTexte";
import { messageErreur } from "./messages";

describe("Normalisation (US-5.2)", () => {
  it.each([
    ["  Dupont  ", "Dupont"],
    ["Le   Gall", "Le Gall"],
    ["\tMarie,  Louise ", "Marie, Louise"],
    ["   ", ""],
    ["He\u0301loi\u0308se", "Héloïse"],
    ["\u00a0Le\u2003Gall\u00a0", "Le Gall"],
    ["Dupont\ufeff", "Dupont\ufeff"],
  ])("normalise « %s » en « %s »", (brut, attendu) => {
    expect(normaliserTexte(brut)).toBe(attendu);
  });

  it.each([
    ["ab12 cd345", "AB12CD345"],
    [" AB12CD345 ", "AB12CD345"],
    ["ab 12 cd 34 5", "AB12CD345"],
    ["AB12\u00a0CD345", "AB12CD345"],
    ["AB12CD345\ufeff", "AB12CD345\ufeff"],
  ])("normalise le numéro « %s » en « %s »", (brut, attendu) => {
    expect(normaliserNumeroDocument(brut)).toBe(attendu);
  });
});

describe("Règles des champs texte (US-5.2)", () => {
  it.each([
    ["nomDeNaissance", "", "OBLIGATOIRE"],
    ["nomDeNaissance", "   ", "OBLIGATOIRE"],
    ["nomDeNaissance", "Dupont-Moreau", undefined],
    ["nomDeNaissance", "D'Artagnan", undefined],
    ["nomDeNaissance", "D’Artagnan", undefined],
    ["nomDeNaissance", "Le Gall", undefined],
    ["nomDeNaissance", "Héloïse", undefined],
    ["nomDeNaissance", "He\u0301loi\u0308se", undefined],
    ["nomDeNaissance", "-", "CARACTERES_INTERDITS"],
    ["nomDeNaissance", "' -", "CARACTERES_INTERDITS"],
    ["prenoms", ",", "CARACTERES_INTERDITS"],
    ["lieuDeNaissance", "(69)", "CARACTERES_INTERDITS"],
    ["nomDeNaissance", "Dupont2", "CARACTERES_INTERDITS"],
    ["nomDeNaissance", "Łukasiewicz", undefined],
    ["nomDeNaissance", "Œuvray", undefined],
    ["nomDeNaissance", "Иванов", "CARACTERES_INTERDITS"],
    ["nomDeNaissance", "Ｄｕｐｏｎｔ", "CARACTERES_INTERDITS"],
    ["nomDeNaissance", "Ⅻ", "CARACTERES_INTERDITS"],
    ["nomDeNaissance", "ª", "CARACTERES_INTERDITS"],
    ["nomDeNaissance", "Dupont×Martin", "CARACTERES_INTERDITS"],
    ["prenoms", "Marie, Ἑλένη", "CARACTERES_INTERDITS"],
    ["lieuDeNaissance", "A Coruña (Espagne)", undefined],
    ["nomDeNaissance", "Dupont@", "CARACTERES_INTERDITS"],
    ["nomDeNaissance", "Marie, Louise", "CARACTERES_INTERDITS"],
    ["nomDeNaissance", "a".repeat(100), undefined],
    ["nomDeNaissance", "a".repeat(101), "TROP_LONG"],
    ["nomDeNaissance", ` ${"a".repeat(100)} `, undefined],
    ["nomDUsage", "", undefined],
    ["nomDUsage", "   ", undefined],
    ["nomDUsage", "Martin", undefined],
    ["nomDUsage", "Martin3", "CARACTERES_INTERDITS"],
    ["nomDUsage", "a".repeat(101), "TROP_LONG"],
    ["prenoms", "", "OBLIGATOIRE"],
    ["prenoms", "Marie, Louise", undefined],
    ["prenoms", "Jean-Pierre", undefined],
    ["prenoms", "Marie; Louise", "CARACTERES_INTERDITS"],
    ["prenoms", "Marie! Louise", "CARACTERES_INTERDITS"],
    ["lieuDeNaissance", "", "OBLIGATOIRE"],
    ["lieuDeNaissance", "Lyon (69)", undefined],
    ["lieuDeNaissance", "Paris 15e (75)", undefined],
    ["lieuDeNaissance", "Madrid (Espagne)", undefined],
    ["lieuDeNaissance", "Saint-Étienne (42)", undefined],
    ["lieuDeNaissance", "Lyon@69", "CARACTERES_INTERDITS"],
    ["lieuDeNaissance", "a".repeat(101), "TROP_LONG"],
    ["numeroDocument", "", "OBLIGATOIRE"],
    ["numeroDocument", "  ", "OBLIGATOIRE"],
    ["numeroDocument", "AB12CD345", undefined],
    ["numeroDocument", "ab12 cd345", undefined],
    ["numeroDocument", "AB12CD34", "FORMAT_NUMERO_DOCUMENT"],
    ["numeroDocument", "AB12CD3456", "FORMAT_NUMERO_DOCUMENT"],
    ["numeroDocument", "AB12-CD345", "FORMAT_NUMERO_DOCUMENT"],
    ["numeroDocument", "AB12CDÉ45", "FORMAT_NUMERO_DOCUMENT"],
  ] as const)("%s « %s » → %s", (champ, valeur, code) => {
    expect(validerChampTexte(champ, valeur)).toBe(code);
  });
});

describe("Messages affichés (US-5.2), qui disent comment corriger", () => {
  it.each([
    ["nomDeNaissance", "OBLIGATOIRE", "Saisissez votre nom de naissance"],
    ["prenoms", "OBLIGATOIRE", "Saisissez vos prénoms"],
    ["lieuDeNaissance", "OBLIGATOIRE", "Saisissez votre lieu de naissance"],
    ["numeroDocument", "OBLIGATOIRE", "Saisissez le numéro du document"],
    [
      "nomDeNaissance",
      "CARACTERES_INTERDITS",
      "Le nom ne peut contenir que des lettres de l'alphabet latin, espaces, traits d'union et apostrophes",
    ],
    [
      "nomDUsage",
      "CARACTERES_INTERDITS",
      "Le nom ne peut contenir que des lettres de l'alphabet latin, espaces, traits d'union et apostrophes",
    ],
    [
      "prenoms",
      "CARACTERES_INTERDITS",
      "Les prénoms ne peuvent contenir que des lettres de l'alphabet latin, espaces, virgules, traits d'union et apostrophes",
    ],
    [
      "lieuDeNaissance",
      "CARACTERES_INTERDITS",
      "Le lieu ne peut contenir que des lettres de l'alphabet latin, chiffres, espaces, traits d'union, apostrophes et parenthèses",
    ],
    ["prenoms", "TROP_LONG", "100 caractères au maximum"],
    [
      "numeroDocument",
      "FORMAT_NUMERO_DOCUMENT",
      "Le numéro du document comporte 9 lettres ou chiffres, par exemple AB12CD345",
    ],
  ] as const)("%s %s : « %s »", (champ, code, message) => {
    expect(messageErreur(champ, code)).toBe(message);
  });
});

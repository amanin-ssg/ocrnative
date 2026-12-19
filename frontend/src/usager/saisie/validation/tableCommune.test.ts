import { describe, expect, it } from "vitest";
import { lireTableCommune } from "../../../test/tableCommune";
import type { ChampTexte } from "../saisieIdentite";
import { validerChampTexte } from "./validationTexte";
import { CHAMPS_DANS_L_ORDRE } from "./validerSaisie";

const CHAMPS_TEXTE: readonly string[] = [
  "nomDeNaissance",
  "nomDUsage",
  "prenoms",
  "lieuDeNaissance",
  "numeroDocument",
] satisfies ChampTexte[];

const table = lireTableCommune();
const lignes = table.filter((ligne) => CHAMPS_TEXTE.includes(ligne.champ));

describe("Contrat front / back : table unique des règles, champs texte (US-5.2, US-5.5)", () => {
  it("ne connaît que les champs du formulaire (un nom mal orthographié serait ignoré)", () => {
    const inconnus = table.filter(
      (l) => !(CHAMPS_DANS_L_ORDRE as readonly string[]).includes(l.champ),
    );
    expect(inconnus).toEqual([]);
  });

  it("lit les lignes des champs texte", () => {
    expect(lignes).toHaveLength(56);
  });

  it.each(lignes.map((l) => [l.champ, l.entree, l.code ?? "valide"] as const))(
    "%s « %s » → %s",
    (champ, entree, code) => {
      expect(validerChampTexte(champ as ChampTexte, entree) ?? "valide").toBe(code);
    },
  );
});

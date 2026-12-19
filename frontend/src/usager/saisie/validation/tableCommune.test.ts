import { describe, expect, it } from "vitest";
import { lireTableCommune } from "../../../test/tableCommune";
import type { ChampTexte } from "../saisieIdentite";
import { validerChampTexte } from "./validationTexte";

const CHAMPS_TEXTE: readonly string[] = [
  "nomDeNaissance",
  "nomDUsage",
  "prenoms",
  "lieuDeNaissance",
  "numeroDocument",
] satisfies ChampTexte[];

const lignes = lireTableCommune().filter((ligne) => CHAMPS_TEXTE.includes(ligne.champ));

describe("Contrat front / back : table unique des règles, champs texte (US-5.2, US-5.5)", () => {
  it("lit les lignes des champs texte", () => {
    expect(lignes.length).toBeGreaterThan(40);
  });

  it.each(lignes.map((l) => [l.champ, l.entree, l.code ?? "valide"] as const))(
    "%s « %s » → %s",
    (champ, entree, code) => {
      expect(validerChampTexte(champ as ChampTexte, entree) ?? "valide").toBe(code);
    },
  );
});

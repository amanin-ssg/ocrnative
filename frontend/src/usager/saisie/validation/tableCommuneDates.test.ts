import { describe, expect, it } from "vitest";
import { AUJOURDHUI_DES_TESTS } from "../../../test/renderRoute";
import { lireTableCommune } from "../../../test/tableCommune";
import type { DateSaisie } from "../saisieIdentite";
import { validerDateExpiration, validerDateNaissance } from "./validationDate";

/** Naissance utilisée par les lignes d'expiration qui n'en donnent pas (convention de la table). */
const NAISSANCE_PAR_DEFAUT = "14/07/1990";

/** « j/m/aaaa », parties vides permises, espaces conservés. */
function enSaisie(entree: string): DateSaisie {
  const [jour = "", mois = "", annee = ""] = entree.split("/");
  return { jour, mois, annee };
}

const lignes = lireTableCommune();
const naissances = lignes.filter((l) => l.champ === "dateDeNaissance");
const expirations = lignes.filter((l) => l.champ === "dateExpiration");

describe("Contrat front / back : table unique des règles, dates (US-5.3, US-5.5)", () => {
  it("lit les lignes des deux dates", () => {
    expect(naissances.length).toBeGreaterThan(20);
    expect(expirations.length).toBeGreaterThan(5);
  });

  it.each(naissances.map((l) => [l.entree, l.code ?? "valide"] as const))(
    "dateDeNaissance « %s » → %s",
    (entree, code) => {
      expect(validerDateNaissance(enSaisie(entree), AUJOURDHUI_DES_TESTS) ?? "valide").toBe(code);
    },
  );

  it.each(
    expirations.map(
      (l) => [l.entree, l.dateDeNaissance ?? NAISSANCE_PAR_DEFAUT, l.code ?? "valide"] as const,
    ),
  )("dateExpiration « %s » (naissance %s) → %s", (entree, naissance, code) => {
    expect(
      validerDateExpiration(enSaisie(entree), enSaisie(naissance), AUJOURDHUI_DES_TESTS) ??
        "valide",
    ).toBe(code);
  });
});

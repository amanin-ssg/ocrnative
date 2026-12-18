import { spawnSync } from "node:child_process";
import { describe, expect, it } from "vitest";

/**
 * Tests des règles d'architecture (US-3.4) : elles passent sur le vrai code
 * et échouent, en nommant le fichier fautif, sur des fixtures volontairement fautives.
 */

const FIXTURES = "architecture/fixtures/src";

function lancer(commande: string, args: string[]) {
  const resultat = spawnSync(`node_modules/.bin/${commande}`, args, { encoding: "utf8" });
  return { code: resultat.status, sortie: `${resultat.stdout}${resultat.stderr}` };
}

const depcruise = (cible: string) =>
  lancer("depcruise", ["--config", ".dependency-cruiser.cjs", "--output-type", "err", cible]);

const eslintArchitecture = (cible: string) =>
  lancer("eslint", ["--config", "eslint.architecture.config.js", "--no-warn-ignored", cible]);

describe("Règles d'architecture du front", () => {
  it("npm run lint:deps réussit sur le code source", () => {
    const resultat = spawnSync("npm", ["run", "--silent", "lint:deps"], { encoding: "utf8" });

    expect(resultat.status, `${resultat.stdout}${resultat.stderr}`).toBe(0);
  });

  describe("appels réseau (ESLint)", () => {
    it("refuse fetch dans un composant, en nommant le fichier", () => {
      const { code, sortie } = eslintArchitecture(`${FIXTURES}/usager/ComposantAvecFetch.tsx`);

      expect(code).not.toBe(0);
      expect(sortie).toContain("ComposantAvecFetch.tsx");
      expect(sortie).toContain("no-restricted-globals");
    });

    it("refuse window.fetch dans un composant", () => {
      const { code, sortie } = eslintArchitecture(`${FIXTURES}/usager/ComposantAvecWindowFetch.ts`);

      expect(code).not.toBe(0);
      expect(sortie).toContain("ComposantAvecWindowFetch.ts");
    });

    it("autorise fetch dans src/shared/adapters/http", () => {
      const { code, sortie } = eslintArchitecture(
        `${FIXTURES}/shared/adapters/http/AdaptateurAvecFetch.ts`,
      );

      expect(code, sortie).toBe(0);
    });
  });

  describe("dépendances entre modules (dependency-cruiser)", () => {
    it.each([
      ["usager-independant-de-agent", "usager/ImporteAgent.ts"],
      ["agent-independant-de-usager", "agent/ImporteUsager.ts"],
      ["shared-independant-des-espaces", "shared/ImporteEspace.ts"],
      ["composants-sans-adaptateur", "usager/ImporteAdaptateur.ts"],
    ])("la règle %s échoue sur %s", (regle, fichier) => {
      const { code, sortie } = depcruise(FIXTURES);

      expect(code).not.toBe(0);
      expect(sortie).toMatch(new RegExp(`${regle}:.*${fichier.replace(".", "\\.")}`));
    });
  });
});

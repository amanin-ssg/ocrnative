import { expect, test } from "@playwright/test";

/**
 * Scénario de #35, lancé à part, backend arrêté (voir README) :
 *   docker compose stop backend && npm run test:backend-arrete
 * Exclu de `npm test`, qui suppose la démo complète.
 */
test(
  "backend arrêté : l'indisponibilité est signalée en moins de 5 secondes",
  { tag: "@backend-arrete" },
  async ({ page }) => {
    await page.goto("/usager");

    await expect(page.getByText("Service momentanément indisponible")).toBeVisible({
      timeout: 5_000,
    });
  },
);

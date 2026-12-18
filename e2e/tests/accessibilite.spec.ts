import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";

test("la démo est accessible : aucune violation axe sur /usager, contrastes compris", async ({
  page,
}) => {
  await page.goto("/usager");
  // Analyse une fois l'état du service affiché, pour inclure le badge et ses contrastes.
  await expect(page.getByText("Service disponible")).toBeVisible();

  const resultat = await new AxeBuilder({ page }).analyze();

  expect(resultat.violations).toEqual([]);
});

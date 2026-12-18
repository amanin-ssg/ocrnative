import { expect, test } from "@playwright/test";

test.describe("Fumée : la démo répond de bout en bout", () => {
  test("la chaîne complète répond : / mène à l'espace usager, service disponible", async ({
    page,
  }) => {
    await page.goto("/");

    await expect(page).toHaveURL(/\/usager$/);
    // « Service disponible » vient de /actuator/health : front, back et base répondent.
    await expect(page.getByText("Service disponible")).toBeVisible();
  });

  test("rechargement direct de l'espace agent", async ({ page }) => {
    await page.goto("/agent");

    await expect(page.getByRole("heading", { level: 1 })).toHaveText(
      "Dossiers à vérifier (cassé exprès)",
    );
  });

  test("page inconnue", async ({ page }) => {
    await page.goto("/adresse-inexistante");

    await expect(page.getByRole("heading", { level: 1 })).toHaveText("Page non trouvée");
  });

  test("surface Actuator limitée", async ({ request }) => {
    const reponse = await request.get("/actuator/env");

    expect(reponse.status()).toBe(404);
  });
});

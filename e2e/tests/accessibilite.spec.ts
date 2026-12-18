import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";

const pages = [
  { chemin: "/usager", titre: "Vos informations d'identité" },
  { chemin: "/agent", titre: "Dossiers à vérifier" },
  { chemin: "/adresse-inexistante", titre: "Page non trouvée" },
];

for (const { chemin, titre } of pages) {
  test(`la démo est accessible : aucune violation axe sur ${chemin}, contrastes compris`, async ({
    page,
  }) => {
    await page.goto(chemin);
    await expect(page.getByRole("heading", { level: 1 })).toHaveText(titre);
    // Analyse une fois l'état du service affiché, pour inclure le badge et ses contrastes.
    await expect(page.getByText("Service disponible")).toBeVisible();

    const resultat = await new AxeBuilder({ page }).analyze();

    expect(resultat.violations).toEqual([]);
  });
}

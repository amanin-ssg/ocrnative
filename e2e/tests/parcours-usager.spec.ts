import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";

/** Avance au clavier jusqu'au champ d'identifiant donné (Tab seulement, sans souris). */
async function tabulerJusqua(page: Page, id: string) {
  for (let i = 0; i < 60; i++) {
    if (await page.evaluate((cible) => document.activeElement?.id === cible, id)) return;
    await page.keyboard.press("Tab");
  }
  throw new Error(`Champ « ${id} » jamais atteint au clavier`);
}

async function remplirAuClavier(page: Page) {
  // Carte valable encore deux ans, quelle que soit la date du jour.
  const expiration = String(new Date().getFullYear() + 2);
  const saisies: [string, string][] = [
    ["nomDeNaissance", "Dupont"],
    ["prenoms", "Marie, Louise"],
    ["dateDeNaissance-jour", "14"],
    ["dateDeNaissance-mois", "07"],
    ["dateDeNaissance-annee", "1990"],
    ["lieuDeNaissance", "Lyon (69)"],
    ["numeroDocument", "AB12CD345"],
    ["dateExpiration-jour", "03"],
    ["dateExpiration-mois", "05"],
    ["dateExpiration-annee", expiration],
  ];
  for (const [id, valeur] of saisies) {
    await tabulerJusqua(page, id);
    await page.keyboard.type(valeur);
  }
}

async function sansDefilementHorizontal(page: Page) {
  const debord = await page.evaluate(
    () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
  );
  expect(debord).toBeLessThanOrEqual(0);
}

async function sansViolationAxe(page: Page) {
  const resultat = await new AxeBuilder({ page }).analyze();
  expect(resultat.violations).toEqual([]);
}

for (const largeur of [1280, 320]) {
  test(`parcours usager au clavier jusqu'à l'étape 2, en ${largeur} px (US-5.6)`, async ({
    page,
  }) => {
    await page.setViewportSize({ width: largeur, height: 900 });
    await page.goto("/usager");
    await expect(page.getByText("Service disponible")).toBeVisible();
    await sansViolationAxe(page);
    const requetes: string[] = [];
    page.on("request", (requete) => {
      if (new URL(requete.url()).pathname.startsWith("/api/")) requetes.push(requete.url());
    });

    await remplirAuClavier(page);
    await page.keyboard.press("Enter");

    await expect(page).toHaveURL(/\/usager\/carte$/);
    await expect(page.getByRole("heading", { level: 1 })).toHaveText("Votre carte d'identité");
    await expect(page.getByRole("heading", { level: 1 })).toBeFocused();
    await expect(page.getByText(/Étape 2 sur 2/)).toBeVisible();
    const recap = page.getByRole("region", { name: "Vos informations" });
    await expect(recap).toContainText("Dupont");
    await expect(recap).toContainText("AB12CD345");
    expect(requetes).toEqual([]);
    await sansDefilementHorizontal(page);
    await sansViolationAxe(page);

    const stockage = await page.evaluate(() =>
      [localStorage, sessionStorage]
        .flatMap((s) => Object.keys(s).map((cle) => `${cle}=${s.getItem(cle) ?? ""}`))
        .join("\n"),
    );
    expect(stockage).not.toMatch(/Dupont|Marie|Lyon|AB12CD345|1990/);

    await page.getByRole("link", { name: "Modifier mes informations" }).click();
    await expect(page).toHaveURL(/\/usager$/);
    await expect(page.getByRole("heading", { level: 1 })).toBeFocused();
    await expect(page.getByLabel(/^Nom de naissance/)).toHaveValue("Dupont");
  });
}

test("un accès direct à l'étape 2 sans saisie ramène à l'étape 1", async ({ page }) => {
  await page.goto("/usager/carte");

  await expect(page).toHaveURL(/\/usager$/);
  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Vos informations d'identité");
});

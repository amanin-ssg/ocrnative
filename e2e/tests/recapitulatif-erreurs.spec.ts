import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";

const MESSAGE_NUMERO =
  "Le numéro du document comporte 9 lettres ou chiffres, par exemple AB12CD345";
const MESSAGE_EXPIRE =
  "Votre carte est expirée : la date d'expiration doit être aujourd'hui ou plus tard";

/** Avance au clavier jusqu'au champ d'identifiant donné (Tab seulement, sans souris). */
async function tabulerJusqua(page: Page, id: string) {
  for (let i = 0; i < 60; i++) {
    if (await page.evaluate((cible) => document.activeElement?.id === cible, id)) return;
    await page.keyboard.press("Tab");
  }
  throw new Error(`Champ « ${id} » jamais atteint au clavier`);
}

/** Saisie au clavier seul, dans l'ordre du formulaire ; « Prénoms » reste vide. */
async function remplirAuClavierAvecTroisErreurs(page: Page) {
  const saisies: [string, string][] = [
    ["nomDeNaissance", "Dupont"],
    ["dateDeNaissance-jour", "14"],
    ["dateDeNaissance-mois", "07"],
    ["dateDeNaissance-annee", "1990"],
    ["lieuDeNaissance", "Lyon (69)"],
    ["numeroDocument", "AB12"],
    ["dateExpiration-jour", "01"],
    ["dateExpiration-mois", "01"],
    ["dateExpiration-annee", "2020"],
  ];
  for (const [id, valeur] of saisies) {
    await tabulerJusqua(page, id);
    await page.keyboard.type(valeur);
  }
}

test.describe("Récapitulatif des erreurs au clavier seul (US-5.4)", () => {
  test("de la soumission au récapitulatif, puis du lien au champ, sans violation axe", async ({
    page,
  }) => {
    // Requêtes vers le backend (les icônes DSFR chargées à l'affichage ne comptent pas).
    const requetes: string[] = [];
    await page.goto("/usager");
    await expect(page.getByText("Service disponible")).toBeVisible();
    page.on("request", (requete) => {
      if (new URL(requete.url()).pathname.startsWith("/api/")) requetes.push(requete.url());
    });

    await remplirAuClavierAvecTroisErreurs(page);
    await page.keyboard.press("Enter");

    const alerte = page.getByRole("alert", { name: "Le formulaire contient 3 erreurs" });
    await expect(alerte).toBeFocused();
    await expect(alerte.getByRole("heading")).toHaveText("Le formulaire contient 3 erreurs");
    await expect(alerte.getByRole("link")).toHaveText([
      "Prénoms : Saisissez vos prénoms",
      `Numéro du document : ${MESSAGE_NUMERO}`,
      `Date d'expiration : ${MESSAGE_EXPIRE}`,
    ]);
    await expect(page).toHaveTitle(/^Erreur : /);
    expect(requetes).toEqual([]);

    const resultat = await new AxeBuilder({ page }).analyze();
    expect(resultat.violations).toEqual([]);

    await page.keyboard.press("Tab");
    await page.keyboard.press("Tab");
    await expect(page.getByRole("link", { name: /^Numéro du document/ })).toBeFocused();
    await page.keyboard.press("Enter");

    await expect(page.getByLabel(/^Numéro du document/)).toBeFocused();
  });
});

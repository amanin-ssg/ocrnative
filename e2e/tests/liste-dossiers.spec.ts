import AxeBuilder from "@axe-core/playwright";
import { expect, test, type APIRequestContext, type Locator, type Page } from "@playwright/test";
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

/** Cartes fictives de démo, reconnues par leur empreinte par le faux fournisseur OCR. */
const carteDeDemo = (nom: string) =>
  readFileSync(fileURLToPath(new URL(`../../demo/cartes/${nom}`, import.meta.url)));

/** Identité de démo du README ; prénoms « Hélène, Louise » pour carte-conforme.png. */
const identite = (prenoms: string) => ({
  nomDeNaissance: "Dupont",
  nomDUsage: "",
  prenoms,
  dateDeNaissance: { jour: "14", mois: "07", annee: "1990" },
  lieuDeNaissance: "Lyon (69)",
  numeroDocument: "AB12CD345",
  dateExpiration: { jour: "03", mois: "05", annee: "2033" },
});

/** Lecture automatique : cycle de 5 s, lecture factice de 2 s dans la démo (#8). */
const DELAI_MAX_LECTURE_MS = 20_000;

test.describe.configure({ timeout: 60_000 });

/** Dépôt par l'API (le parcours usager est prouvé par depot-dossier.spec.ts). */
async function deposer(request: APIRequestContext, carte: string, prenoms: string) {
  const reponse = await request.post("/api/dossiers", {
    multipart: {
      identite: {
        name: "identite.json",
        mimeType: "application/json",
        buffer: Buffer.from(JSON.stringify(identite(prenoms))),
      },
      fichier: { name: carte, mimeType: "image/png", buffer: carteDeDemo(carte) },
    },
  });
  expect(reponse.status()).toBe(201);
  const { numero } = (await reponse.json()) as { numero: string };
  return numero;
}

/** Ligne du tableau dont l'en-tête de ligne est ce numéro. */
function ligne(page: Page, numero: string): Locator {
  return page
    .getByRole("row")
    .filter({ has: page.getByRole("rowheader", { name: numero, exact: true }) });
}

/** Clique « Actualiser la liste » jusqu'à ce que la ligne affiche ce texte (pas d'attente fixe). */
async function actualiserJusqua(page: Page, numero: string, texte: string) {
  await expect
    .poll(
      async () => {
        await page.getByRole("button", { name: "Actualiser la liste" }).click();
        // Lecture sans attente : chaque sondage reste court et régulier.
        if ((await ligne(page, numero).count()) === 0) return "";
        // textContent : innerText applique la mise en majuscules CSS des badges DSFR.
        return (await ligne(page, numero).textContent()) ?? "";
      },
      {
        message: `la ligne ${numero} doit afficher « ${texte} »`,
        timeout: DELAI_MAX_LECTURE_MS,
        intervals: [1_000],
      },
    )
    .toContain(texte);
}

test.describe("Liste des dossiers de l'agent (US-10.5)", () => {
  let conforme: string;
  let avecEcarts: string;
  let enEchec: string;

  test.beforeAll(async ({ playwright }, info) => {
    const request = await playwright.request.newContext({ baseURL: info.project.use.baseURL });
    conforme = await deposer(request, "carte-conforme.png", "Hélène, Louise");
    avecEcarts = await deposer(request, "carte-ecarts.png", "Marie, Louise");
    enEchec = await deposer(request, "carte-echec.png", "Hélène, Louise");
    await request.dispose();
  });

  test("de bout en bout : 0 sur 6, 3 sur 6 et Lecture en échec, après actualisation", async ({
    page,
  }) => {
    await page.goto("/agent");
    await expect(page.getByRole("heading", { level: 1 })).toHaveText("Dossiers à vérifier");
    await expect(
      page.getByRole("table", { name: "Dossiers déposés, du plus récent au plus ancien" }),
    ).toBeVisible();

    await actualiserJusqua(page, conforme, "0 sur 6");
    await expect(ligne(page, conforme)).toContainText("Lecture terminée");
    await actualiserJusqua(page, avecEcarts, "3 sur 6");
    await actualiserJusqua(page, enEchec, "Lecture en échec");
    await expect(ligne(page, enEchec)).toContainText("Cause : document non reconnu");

    // Du plus récent au plus ancien : les trois dépôts de ce test, dans l'ordre inverse.
    const numeros = await page.getByRole("rowheader").allInnerTexts();
    expect(numeros.indexOf(enEchec)).toBeLessThan(numeros.indexOf(avecEcarts));
    expect(numeros.indexOf(avecEcarts)).toBeLessThan(numeros.indexOf(conforme));
  });

  test("filtre « Lecture en échec », ouvre le dossier, puis revient à la liste filtrée", async ({
    page,
  }) => {
    await page.goto("/agent");
    await actualiserJusqua(page, enEchec, "Lecture en échec");

    await page
      .getByRole("combobox", { name: "Statut" })
      .selectOption({ label: "Lecture en échec" });
    await page.getByRole("button", { name: "Filtrer" }).click();

    await expect(page).toHaveURL(/\/agent\?statut=OCR_ECHEC$/);
    await expect(
      page.getByRole("status").filter({ hasText: "« Lecture en échec »" }),
    ).toBeVisible();
    await expect(ligne(page, enEchec)).toBeVisible();
    await expect(ligne(page, conforme)).toHaveCount(0);
    await expect(ligne(page, avecEcarts)).toHaveCount(0);

    await page.getByRole("link", { name: enEchec, exact: true }).click();

    await expect(page).toHaveURL(new RegExp(`/agent/dossiers/${enEchec}$`));
    const titre = page.getByRole("heading", { level: 1, name: `Dossier ${enEchec}` });
    await expect(titre).toBeFocused();

    await page.getByRole("link", { name: "Retour à la liste des dossiers" }).click();

    await expect(page).toHaveURL(/\/agent\?statut=OCR_ECHEC$/);
    await expect(page.getByRole("combobox", { name: "Statut" })).toHaveValue("OCR_ECHEC");
    await expect(ligne(page, enEchec)).toBeVisible();
  });

  for (const largeur of [1280, 320]) {
    test(`/agent sans violation axe en ${String(largeur)} px, seul le tableau défile`, async ({
      page,
    }) => {
      await page.setViewportSize({ width: largeur, height: 900 });
      await page.goto("/agent");
      await expect(ligne(page, conforme)).toBeVisible();
      await expect(page.getByText("Service disponible")).toBeVisible();

      const resultat = await new AxeBuilder({ page }).analyze();

      expect(resultat.violations).toEqual([]);
      expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(largeur);
    });
  }
});

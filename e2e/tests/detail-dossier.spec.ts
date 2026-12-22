import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";
import { actualiserJusqua, deposer, ligne } from "./outils/dossiers";

test.describe.configure({ timeout: 60_000 });

const tableauDeComparaison = (page: Page) =>
  page.getByRole("table", { name: /^Comparaison des informations/ });

/** Ligne de la comparaison dont l'en-tête de ligne est ce champ. */
const ligneDuChamp = (page: Page, champ: string) =>
  tableauDeComparaison(page)
    .getByRole("row")
    .filter({ has: page.getByRole("rowheader", { name: champ, exact: true }) });

/** Ouvre le dossier depuis la liste, une fois sa lecture terminée ou en échec. */
async function ouvrirDepuisLaListe(page: Page, numero: string, texteDeLaLigne: string) {
  await page.goto("/agent");
  await actualiserJusqua(page, numero, texteDeLaLigne);
  await page.getByRole("link", { name: numero, exact: true }).click();
  await expect(page.getByRole("heading", { level: 1, name: `Dossier ${numero}` })).toBeFocused();
}

/** Le recto est réellement décodé par le navigateur (pas seulement présent dans le DOM). */
async function attendreUneImageAffichee(page: Page, alternative: string) {
  const image = page.getByRole("img", { name: alternative, exact: true });
  await expect(image).toBeVisible();
  await expect
    .poll(() => image.evaluate((img: HTMLImageElement) => img.complete && img.naturalWidth))
    .toBeGreaterThan(0);
  return image;
}

test.describe("Détail d'un dossier de l'agent (US-11.6)", () => {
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

  test("conforme : 0 champ en erreur sur 6, six lignes « Conforme », recto affiché", async ({
    page,
  }) => {
    await ouvrirDepuisLaListe(page, conforme, "0 sur 6");

    await expect(page.getByText("0 champ en erreur sur 6")).toBeVisible();
    await expect(tableauDeComparaison(page).getByRole("row")).toHaveCount(7);
    await expect(tableauDeComparaison(page).getByText("Conforme", { exact: true })).toHaveCount(6);
    await attendreUneImageAffichee(
      page,
      `Recto de la carte d'identité déposée pour le dossier ${conforme}`,
    );
    await expect(page.getByText("Image PNG – recto")).toBeVisible();
  });

  test("écarts : 3 champs en erreur sur 6, sur les prénoms, le lieu non lu et le numéro", async ({
    page,
  }) => {
    await ouvrirDepuisLaListe(page, avecEcarts, "3 sur 6");

    await expect(page.getByText("3 champs en erreur sur 6")).toBeVisible();
    await expect(ligneDuChamp(page, "Prénoms")).toContainText("MARIE");
    await expect(ligneDuChamp(page, "Prénoms")).toContainText("Écart");
    await expect(ligneDuChamp(page, "Prénoms")).toContainText("valeurs différentes");
    await expect(ligneDuChamp(page, "Lieu de naissance")).toContainText("Non lu");
    await expect(ligneDuChamp(page, "Lieu de naissance")).toContainText("Écart");
    await expect(ligneDuChamp(page, "Numéro du document")).toContainText("AB12CD845");
    await expect(ligneDuChamp(page, "Numéro du document")).toContainText("Écart");
    await expect(ligneDuChamp(page, "Nom de naissance")).toContainText("Conforme");
  });

  test("échec : lecture impossible avec sa cause, saisies seules, document déposé", async ({
    page,
  }) => {
    await ouvrirDepuisLaListe(page, enEchec, "Lecture en échec");

    await expect(
      page.getByText("Lecture automatique impossible : document non reconnu"),
    ).toBeVisible();
    const saisies = page.getByRole("table", { name: "Informations saisies par l'usager" });
    await expect(saisies).toBeVisible();
    await expect(saisies.getByRole("columnheader", { name: "Lu sur la carte" })).toHaveCount(0);
    await expect(tableauDeComparaison(page)).toHaveCount(0);
    // Précision du BO P1 : un document non reconnu n'est pas présenté comme un recto de carte.
    await attendreUneImageAffichee(page, `Document déposé pour le dossier ${enEchec}`);
  });

  test("numéro inconnu : « Dossier introuvable »", async ({ page }) => {
    await page.goto("/agent/dossiers/OCR-2026-999999");

    await expect(
      page.getByRole("heading", { level: 1, name: "Dossier introuvable" }),
    ).toBeFocused();
    await expect(page.getByText("Aucun dossier ne porte le numéro OCR-2026-999999.")).toBeVisible();
  });

  test("agrandit le document sans le télécharger de nouveau, puis le ferme au clavier", async ({
    page,
  }) => {
    const documents: string[] = [];
    page.on("request", (requete) => {
      if (requete.url().endsWith("/document")) documents.push(requete.url());
    });
    await ouvrirDepuisLaListe(page, conforme, "0 sur 6");
    const recto = await attendreUneImageAffichee(
      page,
      `Recto de la carte d'identité déposée pour le dossier ${conforme}`,
    );
    // Lue avant l'ouverture : la fenêtre montre ensuite une seconde image de même nom.
    const srcDuRecto = (await recto.getAttribute("src")) ?? "";
    const agrandir = page.getByRole("button", { name: "Agrandir le document" });

    await agrandir.click();

    const fenetre = page.getByRole("dialog", { name: `Document déposé – dossier ${conforme}` });
    await expect(fenetre).toBeVisible();
    await expect(fenetre.getByRole("img")).toHaveAttribute("src", srcDuRecto);
    await page.keyboard.press("Escape");
    await expect(fenetre).toBeHidden();
    await expect(agrandir).toBeFocused();
    expect(documents).toHaveLength(1);
  });

  test("revient à la liste filtrée, titre « Dossiers à vérifier » focalisé (#113)", async ({
    page,
  }) => {
    await page.goto("/agent");
    await actualiserJusqua(page, avecEcarts, "3 sur 6");
    await page
      .getByRole("combobox", { name: "Statut" })
      .selectOption({ label: "Lecture terminée" });
    await page.getByRole("button", { name: "Filtrer" }).click();
    await expect(page).toHaveURL(/\/agent\?statut=OCR_TERMINE$/);
    await page.getByRole("link", { name: avecEcarts, exact: true }).click();
    await expect(
      page.getByRole("heading", { level: 1, name: `Dossier ${avecEcarts}` }),
    ).toBeFocused();

    await page.getByRole("link", { name: "Retour à la liste des dossiers" }).click();

    await expect(page).toHaveURL(/\/agent\?statut=OCR_TERMINE$/);
    const titre = page.getByRole("heading", { level: 1, name: "Dossiers à vérifier" });
    await expect(titre).toBeFocused();
    await expect(page.getByRole("combobox", { name: "Statut" })).toHaveValue("OCR_TERMINE");

    // Le retour arrière du navigateur est annoncé de la même façon.
    await page.getByRole("link", { name: avecEcarts, exact: true }).click();
    await expect(
      page.getByRole("heading", { level: 1, name: `Dossier ${avecEcarts}` }),
    ).toBeFocused();
    await page.goBack();
    await expect(titre).toBeFocused();
    await expect(ligne(page, avecEcarts)).toBeVisible();
  });

  test("ni le détail ni le document ne sont gardés en cache (no-store)", async ({ request }) => {
    for (const adresse of [
      `/api/agent/dossiers/${avecEcarts}`,
      `/api/agent/dossiers/${avecEcarts}/document`,
    ]) {
      const reponse = await request.get(adresse);
      expect(reponse.status(), adresse).toBe(200);
      expect(reponse.headers()["cache-control"], adresse).toContain("no-store");
    }
  });

  for (const largeur of [1280, 320]) {
    test(`page d'un dossier sans violation axe en ${String(largeur)} px, sans défilement de la page`, async ({
      page,
    }) => {
      await page.setViewportSize({ width: largeur, height: 900 });
      await ouvrirDepuisLaListe(page, avecEcarts, "3 sur 6");
      await attendreUneImageAffichee(
        page,
        `Recto de la carte d'identité déposée pour le dossier ${avecEcarts}`,
      );
      await expect(page.getByText("Service disponible")).toBeVisible();

      const resultat = await new AxeBuilder({ page }).analyze();

      expect(resultat.violations).toEqual([]);
      expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(largeur);
    });
  }
});

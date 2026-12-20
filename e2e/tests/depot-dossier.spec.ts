import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Locator, type Page } from "@playwright/test";
import { createHash } from "node:crypto";
import { readFileSync, statSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { dossierEnBase, empreinteDeLaPiece } from "./outils/demo";

/** Fichiers synthétiques, jamais une vraie pièce : cartes fictives de démo et PDF vide. */
const fichier = (nom: string) => fileURLToPath(new URL(`../fichiers/${nom}`, import.meta.url));
// Carte de démo reconnue par le faux fournisseur OCR (README, « Lecture OCR factice »).
const RECTO = fileURLToPath(new URL("../../demo/cartes/carte-conforme.png", import.meta.url));
const DEUX_PAGES = fichier("deux-pages.pdf");
const MO = 1024 * 1024;

/** Avance au clavier jusqu'à l'élément d'identifiant donné (Tab seulement). */
async function tabulerJusqua(page: Page, id: string) {
  for (let i = 0; i < 60; i++) {
    if (await page.evaluate((cible) => document.activeElement?.id === cible, id)) return;
    await page.keyboard.press("Tab");
  }
  throw new Error(`« ${id} » jamais atteint au clavier`);
}

/** Étape 1 remplie au clavier, puis arrivée à l'étape 2. */
async function arriverALEtape2(page: Page) {
  await page.goto("/usager");
  await expect(page.getByText("Service disponible")).toBeVisible();
  // Identité de démo du README, celle que porte carte-conforme.png.
  const saisies: [string, string][] = [
    ["nomDeNaissance", "Dupont"],
    ["prenoms", "Hélène, Louise"],
    ["dateDeNaissance-jour", "14"],
    ["dateDeNaissance-mois", "07"],
    ["dateDeNaissance-annee", "1990"],
    ["lieuDeNaissance", "Lyon (69)"],
    ["numeroDocument", "AB12CD345"],
    ["dateExpiration-jour", "03"],
    ["dateExpiration-mois", "05"],
    ["dateExpiration-annee", "2033"],
  ];
  for (const [id, valeur] of saisies) {
    await tabulerJusqua(page, id);
    await page.keyboard.type(valeur);
  }
  await page.keyboard.press("Enter");
  await expect(page).toHaveURL(/\/usager\/carte$/);
}

const champFichier = (page: Page) => page.getByLabel(/^Photo ou scan du recto de votre carte/);

/** Envoi au clavier : tabulation jusqu'au bouton, puis Entrée. */
async function envoyerAuClavier(page: Page) {
  const bouton = page.getByRole("button", { name: "Envoyer mon dossier" });
  for (let i = 0; i < 30 && !(await bouton.evaluate((b) => b === document.activeElement)); i++) {
    await page.keyboard.press("Tab");
  }
  await expect(bouton).toBeFocused();
  await page.keyboard.press("Enter");
}

async function sansDefilementHorizontal(page: Page) {
  const debord = await page.evaluate(
    () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
  );
  expect(debord).toBeLessThanOrEqual(0);
}

/** Le texte de l'élément tient sur une ligne : une seule boîte de ligne. */
async function surUneLigne(element: Locator) {
  return element.evaluate((noeud) => {
    const plage = document.createRange();
    plage.selectNodeContents(noeud);
    const lignes = new Set([...plage.getClientRects()].map((r) => Math.round(r.top)));
    return lignes.size === 1;
  });
}

async function sansViolationAxe(page: Page) {
  const resultat = await new AxeBuilder({ page }).analyze();
  expect(resultat.violations).toEqual([]);
}

for (const largeur of [1280, 320]) {
  test(`dépôt complet au clavier jusqu'en base et sur disque, en ${largeur} px (US-6.6)`, async ({
    page,
  }) => {
    await page.setViewportSize({ width: largeur, height: 900 });
    await arriverALEtape2(page);

    await champFichier(page).setInputFiles(RECTO);
    await expect(page.getByText(/^carte-conforme\.png – /)).toBeVisible();
    await sansDefilementHorizontal(page);
    await sansViolationAxe(page);
    await champFichier(page).focus();
    await envoyerAuClavier(page);

    await expect(page).toHaveURL(/\/usager\/confirmation$/);
    const titre = page.getByRole("heading", { level: 1 });
    await expect(titre).toHaveText("Dossier envoyé");
    await expect(titre).toBeFocused();
    const numero = (await page.getByText(/^OCR-\d{4}-\d{6}$/).textContent()) ?? "";
    // Année du runner : le backend compte à Paris, écart possible le 31/12 entre 23 h et minuit UTC.
    expect(numero).toMatch(new RegExp(`^OCR-${new Date().getFullYear()}-\\d{6}$`));
    await expect(page.getByText("Conservez ce numéro : il identifie votre dossier.")).toBeVisible();
    // Le numéro tient sur une seule ligne, même à 320 px (retour du BA sur #60).
    expect(await surUneLigne(page.getByText(numero, { exact: true }))).toBe(true);
    await sansDefilementHorizontal(page);
    await sansViolationAxe(page);

    const dossier = dossierEnBase(numero);
    // Le dépôt crée le dossier SOUMIS ; le traitement de lecture (#8), actif dans la démo, peut déjà l'avoir pris.
    // L'attente de OCR_TERMINE est le sujet de l'e2e de #84.
    expect(["SOUMIS", "OCR_EN_COURS", "OCR_TERMINE"]).toContain(dossier?.statut);
    expect(dossier?.taille).toBe(statSync(RECTO).size);
    // Le fichier stocké est bien celui envoyé, octet pour octet.
    const empreinte = createHash("sha256").update(readFileSync(RECTO)).digest("hex");
    expect(empreinteDeLaPiece(dossier?.reference ?? "")).toBe(empreinte);

    // Parcours terminé : la saisie est effacée.
    await page.goto("/usager/carte");
    await expect(page).toHaveURL(/\/usager$/);
    await expect(page.getByLabel(/^Nom de naissance/)).toHaveValue("");
  });
}

test("un PDF de deux pages est refusé par le backend, sous le champ (US-6.6)", async ({ page }) => {
  await arriverALEtape2(page);
  await champFichier(page).setInputFiles(DEUX_PAGES);

  await page.getByRole("button", { name: "Envoyer mon dossier" }).click();

  const message = "Le PDF doit contenir une seule page : le recto de votre carte";
  await expect(page.getByRole("alert", { name: "Le formulaire contient 1 erreur" })).toBeFocused();
  await expect(champFichier(page)).toHaveAttribute("aria-invalid", "true");
  await expect(champFichier(page)).toHaveAccessibleDescription(new RegExp(message));
  await expect(page).toHaveURL(/\/usager\/carte$/);
});

test("un fichier de 12 Mo est refusé : à l'écran, et par nginx s'il est envoyé (US-6.6)", async ({
  page,
}) => {
  const lourd = Buffer.alloc(12 * MO, 0);
  lourd.set([0xff, 0xd8, 0xff, 0xe0]);
  const message = /Le fichier dépasse 10 Mo : choisissez un fichier plus léger/;

  // L'interface le refuse avant tout envoi.
  await arriverALEtape2(page);
  await champFichier(page).setInputFiles({
    name: "lourd.jpg",
    mimeType: "image/jpeg",
    buffer: lourd,
  });
  await page.getByRole("button", { name: "Envoyer mon dossier" }).click();
  await expect(champFichier(page)).toHaveAccessibleDescription(message);

  // Envoyé quand même (client modifié), nginx répond 413 avec le corps du contrat ; sa
  // traduction par le front est couverte par le test unitaire de HttpDepotDossier.
  const reponse = await page.request.post("/api/dossiers", {
    multipart: {
      identite: { name: "identite.json", mimeType: "application/json", buffer: Buffer.from("{}") },
      fichier: { name: "lourd.jpg", mimeType: "image/jpeg", buffer: lourd },
    },
  });
  expect(reponse.status()).toBe(413);
  expect(await reponse.json()).toEqual({
    erreurs: [{ champ: "fichier", code: "FICHIER_TROP_LOURD" }],
  });
});

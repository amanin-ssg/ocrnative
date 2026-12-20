import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Locator, type Page } from "@playwright/test";
import { createHash } from "node:crypto";
import { readFileSync, statSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { comparaison, dossierEnBase, empreinteDeLaPiece, lectureOcr } from "./outils/demo";

/** Fichiers synthétiques, jamais une vraie pièce : cartes fictives de démo et PDF vide. */
const fichier = (nom: string) => fileURLToPath(new URL(`../fichiers/${nom}`, import.meta.url));
// Carte de démo reconnue par le faux fournisseur OCR (README, « Lecture OCR factice »).
const carteDeDemo = (nom: string) =>
  fileURLToPath(new URL(`../../demo/cartes/${nom}`, import.meta.url));
const RECTO = carteDeDemo("carte-conforme.png");
const CARTE_NON_RECONNUE = carteDeDemo("carte-echec.png");
const CARTE_AVEC_ECARTS = carteDeDemo("carte-ecarts.png");
/** Champs comparés à la lecture, dans l'ordre du formulaire (#9). */
const CHAMPS_COMPARES = [
  "nomDeNaissance",
  "prenoms",
  "dateDeNaissance",
  "lieuDeNaissance",
  "numeroDocument",
  "dateExpiration",
];
/** Lecture automatique : cycle de 5 s, lecture factice de 2 s dans la démo (#8). */
const DELAI_MAX_LECTURE_MS = 20_000;

// Chaque parcours peut attendre la lecture automatique jusqu'à 20 s.
test.describe.configure({ timeout: 60_000 });

/** Attend, par sondage borné de la base, que le dossier atteigne ce statut. */
async function attendreStatut(numero: string, statut: string) {
  await expect
    .poll(() => dossierEnBase(numero)?.statut, {
      message: `le dossier ${numero} doit passer à ${statut}`,
      timeout: DELAI_MAX_LECTURE_MS,
      intervals: [500],
    })
    .toBe(statut);
}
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
async function arriverALEtape2(page: Page, prenoms = "Hélène, Louise") {
  await page.goto("/usager");
  await expect(page.getByText("Service disponible")).toBeVisible();
  // Identité de démo du README ; prénoms « Hélène, Louise » pour carte-conforme.png.
  const saisies: [string, string][] = [
    ["nomDeNaissance", "Dupont"],
    ["prenoms", prenoms],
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
  test(`dépôt complet au clavier, en base, sur disque et lu par l'OCR sans écart, en ${largeur} px (US-6.6, US-8.5, US-9.4)`, async ({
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

    // Lecture automatique (#8) : le faux fournisseur reconnaît la carte de démo conforme.
    await attendreStatut(numero, "OCR_TERMINE");
    expect(lectureOcr(numero)).toEqual([
      "DUPONT",
      "HELENE, LOUISE",
      "14 07 1990",
      "LYON (69)",
      "AB12CD345",
      "03 05 2033",
    ]);
    // Comparaison (#9) : les 6 champs comparés sont conformes, aucun en erreur.
    const champs = comparaison(numero);
    expect(champs.map((c) => c.champ)).toEqual(CHAMPS_COMPARES);
    expect(champs.filter((c) => c.verdict !== "CONFORME")).toEqual([]);

    // Parcours terminé : la saisie est effacée.
    await page.goto("/usager/carte");
    await expect(page).toHaveURL(/\/usager$/);
    await expect(page.getByLabel(/^Nom de naissance/)).toHaveValue("");
  });
}

test("une carte non reconnue passe à OCR_ECHEC avec sa cause, sans comparaison (US-8.5, US-9.4)", async ({
  page,
}) => {
  await arriverALEtape2(page);
  await champFichier(page).setInputFiles(CARTE_NON_RECONNUE);

  await page.getByRole("button", { name: "Envoyer mon dossier" }).click();

  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Dossier envoyé");
  const numero = (await page.getByText(/^OCR-\d{4}-\d{6}$/).textContent()) ?? "";
  await attendreStatut(numero, "OCR_ECHEC");
  expect(dossierEnBase(numero)?.causeEchec).toBe("DOCUMENT_NON_RECONNU");
  expect(lectureOcr(numero)).toBeUndefined();
  expect(comparaison(numero)).toEqual([]);
});

test("une carte avec écarts donne 3 champs en erreur, saisie Dupont / Marie, Louise (US-9.4)", async ({
  page,
}) => {
  // Identité du README pour carte-ecarts.png : seuls les prénoms diffèrent de la carte conforme.
  await arriverALEtape2(page, "Marie, Louise");
  await champFichier(page).setInputFiles(CARTE_AVEC_ECARTS);

  await page.getByRole("button", { name: "Envoyer mon dossier" }).click();

  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Dossier envoyé");
  const numero = (await page.getByText(/^OCR-\d{4}-\d{6}$/).textContent()) ?? "";
  await attendreStatut(numero, "OCR_TERMINE");
  expect(lectureOcr(numero)).toEqual([
    "DUPONT",
    "MARIE",
    "14 07 1990",
    "",
    "AB12CD845",
    "03 05 2033",
  ]);
  // Comparaison (#9) : 3 champs en erreur, avec leur motif.
  const champs = comparaison(numero);
  expect(champs.map((c) => c.champ)).toEqual(CHAMPS_COMPARES);
  expect(champs.filter((c) => c.verdict === "EN_ERREUR")).toEqual([
    { champ: "prenoms", verdict: "EN_ERREUR", motif: "VALEURS_DIFFERENTES" },
    { champ: "lieuDeNaissance", verdict: "EN_ERREUR", motif: "NON_LU_ILLISIBLE" },
    { champ: "numeroDocument", verdict: "EN_ERREUR", motif: "VALEURS_DIFFERENTES" },
  ]);
});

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

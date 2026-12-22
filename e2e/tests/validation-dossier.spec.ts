import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Locator, type Page } from "@playwright/test";
import { actualiserJusqua, carteDeDemo, deposer, ligne } from "./outils/dossiers";
import { comparaison, dossierEnBase, lectureOcr, valeursRetenues } from "./outils/demo";

// Chaque scénario peut attendre la lecture automatique jusqu'à 20 s.
test.describe.configure({ timeout: 90_000 });

const LIEU_CORRIGE = "Lyon 3e (69)";
const DATE_DE_VALIDATION = /^Dossier validé le \d{2}\/\d{2}\/\d{4}$/;

const sectionDecision = (page: Page) => page.getByRole("region", { name: /^Décision de l'agent/ });
const groupe = (page: Page, champ: string) =>
  page.getByRole("group", { name: `${champ} : valeur à retenir`, exact: true });
const fenetre = (page: Page) => page.getByRole("dialog", { name: /^Valider le dossier/ });
const tableauRetenu = (page: Page) => page.getByRole("table", { name: /^Valeurs retenues/ });

/** Case DSFR : l'input est masqué sous son libellé, on clique le libellé comme l'agent. */
async function cocher(page: Page, caseOuRadio: Locator) {
  const id = await caseOuRadio.getAttribute("id");
  await page.locator(`label[for="${id ?? ""}"]`).click();
  await expect(caseOuRadio).toBeChecked();
}

async function choisir(page: Page, nom: string, dans = page.locator("body")) {
  await cocher(page, dans.getByRole("radio", { name: nom, exact: true }));
}

/** Ouvre le dossier depuis la liste, une fois sa lecture terminée ou en échec. */
async function ouvrirDepuisLaListe(page: Page, numero: string, texteDeLaLigne: string) {
  await page.goto("/agent");
  await actualiserJusqua(page, numero, texteDeLaLigne);
  await page.getByRole("link", { name: numero, exact: true }).click();
  await expect(page.getByRole("heading", { level: 1, name: `Dossier ${numero}` })).toBeFocused();
  await expect(sectionDecision(page)).toBeVisible();
}

/** Décision du README pour carte-ecarts.png : prénoms = saisie, lieu = correction, numéro = lu. */
async function trancherLesEcarts(page: Page) {
  await choisir(page, "Saisie de l'usager : Marie, Louise");
  const lieu = groupe(page, "Lieu de naissance");
  await choisir(page, "Autre valeur (correction)", lieu);
  await lieu.getByRole("textbox", { name: /^Valeur corrigée/ }).fill(LIEU_CORRIGE);
  await choisir(page, "Lecture de la carte : AB12CD845");
}

/** « Valider le dossier… » ouvre la confirmation, focus sur son titre. */
async function demanderLaConfirmation(page: Page, numero: string) {
  await page.getByRole("button", { name: "Valider le dossier…" }).click();
  await expect(fenetre(page)).toBeVisible();
  await expect(
    fenetre(page).getByRole("heading", { name: `Valider le dossier ${numero} ?` }),
  ).toBeFocused();
}

async function confirmer(page: Page) {
  await fenetre(page).getByRole("button", { name: "Confirmer la validation" }).click();
}

async function sansViolationAxe(page: Page) {
  const resultat = await new AxeBuilder({ page }).analyze();
  expect(resultat.violations).toEqual([]);
}

async function sansDefilementHorizontal(page: Page) {
  const debord = await page.evaluate(
    () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
  );
  expect(debord).toBeLessThanOrEqual(0);
}

/** Saisie de l'usager par l'interface, identité du README pour carte-ecarts.png. */
async function deposerParLInterface(page: Page) {
  await page.goto("/usager");
  await expect(page.getByText("Service disponible")).toBeVisible();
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
    ["dateExpiration-annee", "2033"],
  ];
  for (const [id, valeur] of saisies) await page.locator(`#${id}`).fill(valeur);
  await page.getByRole("button", { name: /^Continuer/ }).click();
  await expect(page).toHaveURL(/\/usager\/carte$/);
  await page.getByLabel(/^Photo ou scan du recto de votre carte/).setInputFiles({
    name: "carte-ecarts.png",
    mimeType: "image/png",
    buffer: carteDeDemo("carte-ecarts.png"),
  });
  await page.getByRole("button", { name: "Envoyer mon dossier" }).click();
  await expect(page.getByRole("heading", { level: 1 })).toHaveText("Dossier envoyé");
  return (await page.getByText(/^OCR-\d{4}-\d{6}$/).textContent()) ?? "";
}

test("du dépôt à la validation : 3 écarts tranchés, lecture seule, liste « Validé », base (US-12.6)", async ({
  page,
}) => {
  const numero = await deposerParLInterface(page);

  await ouvrirDepuisLaListe(page, numero, "3 sur 6");
  const lectureAvant = lectureOcr(numero);
  const comparaisonAvant = comparaison(numero);
  await trancherLesEcarts(page);
  await demanderLaConfirmation(page, numero);
  await expect(fenetre(page).getByText(LIEU_CORRIGE)).toBeVisible();
  await expect(fenetre(page).getByText("Correction de l'agent")).toBeVisible();
  const reponse = page.waitForResponse(
    (r) =>
      r.url().endsWith(`/api/agent/dossiers/${numero}/validation`) &&
      r.request().method() === "POST",
  );
  await confirmer(page);

  // Réponse de validation : jamais gardée en cache.
  expect((await reponse).status()).toBe(200);
  expect((await reponse).headers()["cache-control"]).toContain("no-store");
  const alerte = page.getByText(DATE_DE_VALIDATION);
  await expect(alerte).toBeVisible();
  await expect(
    page.getByText("1 correction, 1 valeur lue retenue.", { exact: false }),
  ).toBeVisible();
  await expect(sectionDecision(page)).toHaveCount(0);
  await expect(page.getByRole("button", { name: "Valider le dossier…" })).toHaveCount(0);
  const lieu = tableauRetenu(page)
    .getByRole("row")
    .filter({ has: page.getByRole("rowheader", { name: "Lieu de naissance", exact: true }) });
  await expect(lieu).toContainText(LIEU_CORRIGE);
  await expect(lieu).toContainText("Correction de l'agent");

  // Le dossier reste en lecture seule à la réouverture.
  await page.reload();
  await expect(tableauRetenu(page)).toBeVisible();
  await expect(sectionDecision(page)).toHaveCount(0);

  // Liste filtrée sur « Validé ».
  await page.goto("/agent");
  await page.getByRole("combobox", { name: "Statut" }).selectOption({ label: "Validé" });
  await page.getByRole("button", { name: "Filtrer" }).click();
  await expect(ligne(page, numero)).toContainText("Validé");

  // Base : 6 valeurs retenues ; saisie, lecture et comparaison inchangées.
  expect(dossierEnBase(numero)?.statut).toBe("VALIDE");
  expect(valeursRetenues(numero)).toEqual([
    { champ: "nomDeNaissance", origine: "SAISIE", valeur: "Dupont", correctionBrute: "" },
    { champ: "prenoms", origine: "SAISIE", valeur: "Marie, Louise", correctionBrute: "" },
    { champ: "dateDeNaissance", origine: "SAISIE", valeur: "14/07/1990", correctionBrute: "" },
    {
      champ: "lieuDeNaissance",
      origine: "CORRECTION",
      valeur: LIEU_CORRIGE,
      correctionBrute: LIEU_CORRIGE,
    },
    { champ: "numeroDocument", origine: "LECTURE", valeur: "AB12CD845", correctionBrute: "" },
    { champ: "dateExpiration", origine: "SAISIE", valeur: "03/05/2033", correctionBrute: "" },
  ]);
  expect(lectureOcr(numero)).toEqual(lectureAvant);
  expect(comparaison(numero)).toEqual(comparaisonAvant);
});

test("conforme : aucun écart à trancher, validation directe après confirmation (US-12.6)", async ({
  page,
  request,
}) => {
  const numero = await deposer(request, "carte-conforme.png", "Hélène, Louise");
  await ouvrirDepuisLaListe(page, numero, "0 sur 6");

  await expect(
    sectionDecision(page).getByText(
      "Aucun écart : les valeurs saisies par l'usager seront retenues.",
    ),
  ).toBeVisible();
  await expect(sectionDecision(page).getByRole("group")).toHaveCount(0);
  await demanderLaConfirmation(page, numero);
  await confirmer(page);

  await expect(page.getByText(DATE_DE_VALIDATION)).toBeVisible();
  expect(valeursRetenues(numero).map((v) => v.origine)).toEqual(Array(6).fill("SAISIE"));
});

test("échec de lecture : la case de contrôle manuel est exigée, puis le dossier est validé (US-12.6)", async ({
  page,
  request,
}) => {
  const numero = await deposer(request, "carte-echec.png", "Hélène, Louise");
  await ouvrirDepuisLaListe(page, numero, "Lecture en échec");
  await expect(sectionDecision(page).getByRole("heading", { level: 2 })).toHaveText(
    "Décision de l'agent : contrôle manuel",
  );

  await page.getByRole("button", { name: "Valider le dossier…" }).click();
  const recapitulatif = page.getByRole("alert").filter({ hasText: "Contrôle manuel" });
  await expect(recapitulatif).toBeFocused();
  await expect(fenetre(page)).toHaveCount(0);

  const caseACocher = page.getByRole("checkbox", { name: /^J'ai contrôlé ces informations/ });
  await cocher(page, caseACocher);
  await demanderLaConfirmation(page, numero);
  await confirmer(page);

  await expect(page.getByText(DATE_DE_VALIDATION)).toBeVisible();
  const enBase = dossierEnBase(numero);
  expect(enBase?.statut).toBe("VALIDE");
  // Validé après un échec : la cause est gardée, aucune lecture n'apparaît.
  expect(enBase?.causeEchec).not.toBe("");
  expect(valeursRetenues(numero)).toHaveLength(6);
});

test("erreurs : écart non tranché puis correction invalide, sans fenêtre de confirmation (US-12.6)", async ({
  page,
  request,
}) => {
  const numero = await deposer(request, "carte-ecarts.png", "Marie, Louise");
  await ouvrirDepuisLaListe(page, numero, "3 sur 6");

  await page.getByRole("button", { name: "Valider le dossier…" }).click();
  const recapitulatif = page.getByRole("alert", { name: /^La décision contient 3 erreurs/ });
  await expect(recapitulatif).toBeFocused();
  await expect(fenetre(page)).toHaveCount(0);
  await recapitulatif
    .getByRole("link", { name: "Prénoms : Choisissez la valeur à retenir pour « Prénoms »" })
    .click();
  await expect(
    page.getByRole("radio", { name: "Saisie de l'usager : Marie, Louise", exact: true }),
  ).toBeFocused();

  await trancherLesEcarts(page);
  const correction = groupe(page, "Lieu de naissance").getByRole("textbox", {
    name: /^Valeur corrigée/,
  });
  await correction.fill("Lyon@");
  await page.getByRole("button", { name: "Valider le dossier…" }).click();

  const message =
    "Le lieu ne peut contenir que des lettres de l'alphabet latin, chiffres, espaces, traits d'union, apostrophes et parenthèses";
  await expect(
    page.getByRole("alert").getByRole("link", { name: `Lieu de naissance : ${message}` }),
  ).toBeVisible();
  await expect(correction).toHaveAttribute("aria-invalid", "true");
  await expect(fenetre(page)).toHaveCount(0);
  expect(dossierEnBase(numero)?.statut).toBe("OCR_TERMINE");
  expect(valeursRetenues(numero)).toEqual([]);
});

test("conflit : la seconde page qui valide le même dossier est prévenue (US-12.6)", async ({
  browser,
  request,
}) => {
  const numero = await deposer(request, "carte-ecarts.png", "Marie, Louise");
  const premiere = await browser.newPage();
  const seconde = await browser.newPage();
  try {
    await ouvrirDepuisLaListe(premiere, numero, "3 sur 6");
    await ouvrirDepuisLaListe(seconde, numero, "3 sur 6");

    await trancherLesEcarts(premiere);
    await demanderLaConfirmation(premiere, numero);
    await confirmer(premiere);
    await expect(premiere.getByText(DATE_DE_VALIDATION)).toBeVisible();

    await trancherLesEcarts(seconde);
    await demanderLaConfirmation(seconde, numero);
    await confirmer(seconde);
    await expect(seconde.getByText("Ce dossier a déjà été validé")).toBeVisible();
    // Le détail relu montre la décision de la première page, en lecture seule.
    await expect(tableauRetenu(seconde)).toBeVisible();
    await expect(sectionDecision(seconde)).toHaveCount(0);
  } finally {
    await premiere.close();
    await seconde.close();
  }
});

for (const largeur of [1280, 320]) {
  test(`accessibilité de la décision, de la confirmation et de la lecture seule en ${largeur} px (US-12.6)`, async ({
    page,
    request,
  }) => {
    await page.setViewportSize({ width: largeur, height: 900 });
    const numero = await deposer(request, "carte-ecarts.png", "Marie, Louise");
    await ouvrirDepuisLaListe(page, numero, "3 sur 6");

    await sansViolationAxe(page);
    await sansDefilementHorizontal(page);

    await trancherLesEcarts(page);
    await demanderLaConfirmation(page, numero);
    await sansViolationAxe(page);
    await sansDefilementHorizontal(page);

    // Échap referme sans valider et rend le focus au bouton.
    await page.keyboard.press("Escape");
    await expect(fenetre(page)).toHaveCount(0);
    await expect(page.getByRole("button", { name: "Valider le dossier…" })).toBeFocused();

    await demanderLaConfirmation(page, numero);
    await confirmer(page);
    await expect(page.getByText(DATE_DE_VALIDATION)).toBeVisible();
    await sansViolationAxe(page);
    await sansDefilementHorizontal(page);

    const cadre = page.getByRole("region", { name: "Valeurs retenues" });
    const { defilement, focalisable } = await cadre.evaluate((noeud) => ({
      defilement: noeud.scrollWidth - noeud.clientWidth,
      focalisable: noeud.tabIndex === 0,
    }));
    // #150 (maquette 26) : en bureau, les 5 colonnes, dont « Valeur retenue », se lisent sans
    // défiler ; en 320 px, le tableau défile dans son cadre, atteignable au clavier (#125).
    expect(defilement <= 0).toBe(largeur >= 1280);
    expect(focalisable).toBe(true);
  });
}

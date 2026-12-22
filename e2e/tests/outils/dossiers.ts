import { expect, type APIRequestContext, type Locator, type Page } from "@playwright/test";
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";

/** Cartes fictives de démo, reconnues par leur empreinte par le faux fournisseur OCR. */
export const carteDeDemo = (nom: string) =>
  readFileSync(fileURLToPath(new URL(`../../../demo/cartes/${nom}`, import.meta.url)));

/** Identité de démo du README ; prénoms « Hélène, Louise » pour carte-conforme.png. */
export const identite = (prenoms: string) => ({
  nomDeNaissance: "Dupont",
  nomDUsage: "",
  prenoms,
  dateDeNaissance: { jour: "14", mois: "07", annee: "1990" },
  lieuDeNaissance: "Lyon (69)",
  numeroDocument: "AB12CD345",
  dateExpiration: { jour: "03", mois: "05", annee: "2033" },
});

/** Lecture automatique : cycle de 5 s, lecture factice de 2 s dans la démo (#8). */
export const DELAI_MAX_LECTURE_MS = 20_000;

/** Dépôt par l'API (le parcours usager est prouvé par depot-dossier.spec.ts). */
export async function deposer(request: APIRequestContext, carte: string, prenoms: string) {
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
export function ligne(page: Page, numero: string): Locator {
  return page
    .getByRole("row")
    .filter({ has: page.getByRole("rowheader", { name: numero, exact: true }) });
}

/** Clique « Actualiser la liste » jusqu'à ce que la ligne affiche ce texte (pas d'attente fixe). */
export async function actualiserJusqua(page: Page, numero: string, texte: string) {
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

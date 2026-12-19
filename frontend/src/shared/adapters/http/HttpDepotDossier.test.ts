// jsdom remplace FormData et Blob par les siens, que le fetch de Node ne sait pas envoyer :
// l'adaptateur est testé avec les implémentations natives, celles du navigateur réel.
// @vitest-environment node
import { delay, http, HttpResponse } from "msw";
import { setupServer } from "msw/node";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import type { ResultatDepot } from "../../depot/DepotDossier";
import {
  fichierDeTest,
  IDENTITE_DE_TEST,
  verifierContratDepotDossier,
} from "../../../test/contrats/depotDossierContract";
import { DELAI_MAXIMAL_DEPOT_MS, HttpDepotDossier } from "./HttpDepotDossier";

const BACKEND = "http://backend.test";
const DOSSIERS = `${BACKEND}/api/dossiers`;

const server = setupServer();
beforeAll(() => server.listen({ onUnhandledFrame: "error" }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

const reponse = (resultat: ResultatDepot) => {
  switch (resultat.issue) {
    case "depose":
      return HttpResponse.json(
        { numero: resultat.numero },
        { status: 201, headers: { Location: `/api/dossiers/${resultat.numero}` } },
      );
    case "refuse":
      return HttpResponse.json({ erreurs: resultat.erreurs }, { status: 400 });
    case "panne":
      return HttpResponse.error();
  }
};

verifierContratDepotDossier("L'adaptateur HTTP", (resultat) => {
  server.use(http.post(DOSSIERS, () => reponse(resultat)));
  return new HttpDepotDossier(BACKEND);
});

describe("HttpDepotDossier : requête multipart vers POST /api/dossiers", () => {
  it("envoie l'identité en JSON et le fichier avec son nom d'origine", async () => {
    let identite: unknown;
    let fichier: File | undefined;
    server.use(
      http.post(DOSSIERS, async ({ request }) => {
        const formulaire = await request.formData();
        const partie = formulaire.get("identite");
        identite = partie instanceof Blob ? JSON.parse(await partie.text()) : undefined;
        const recu = formulaire.get("fichier");
        fichier = recu instanceof File ? recu : undefined;
        return HttpResponse.json({ numero: "OCR-2026-000042" }, { status: 201 });
      }),
    );

    await new HttpDepotDossier(BACKEND).deposer(IDENTITE_DE_TEST, fichierDeTest());

    expect(identite).toEqual(IDENTITE_DE_TEST);
    expect(fichier?.name).toBe("carte-recto.jpg");
    expect(await fichier?.text()).toBe("recto");
  });
});

describe("HttpDepotDossier : traduction des réponses", () => {
  const depot = new HttpDepotDossier(BACKEND);
  const deposer = () => depot.deposer(IDENTITE_DE_TEST, fichierDeTest());

  it("traduit un 413 JSON en FICHIER_TROP_LOURD sur le fichier", async () => {
    server.use(
      http.post(DOSSIERS, () =>
        HttpResponse.json(
          { erreurs: [{ champ: "fichier", code: "FICHIER_TROP_LOURD" }] },
          { status: 413 },
        ),
      ),
    );

    await expect(deposer()).resolves.toEqual({
      issue: "refuse",
      erreurs: [{ champ: "fichier", code: "FICHIER_TROP_LOURD" }],
    });
  });

  it("traduit un 413 en HTML (nginx) en FICHIER_TROP_LOURD sur le fichier", async () => {
    server.use(
      http.post(DOSSIERS, () =>
        HttpResponse.html("<html><body>413 Request Entity Too Large</body></html>", {
          status: 413,
        }),
      ),
    );

    await expect(deposer()).resolves.toEqual({
      issue: "refuse",
      erreurs: [{ champ: "fichier", code: "FICHIER_TROP_LOURD" }],
    });
  });

  it.each([
    ["un 400 au corps HTML", () => HttpResponse.html("<html>Bad Request</html>", { status: 400 })],
    ["un 400 sans liste d'erreurs", () => HttpResponse.json({ message: "?" }, { status: 400 })],
    [
      "un 400 aux erreurs mal formées",
      () => HttpResponse.json({ erreurs: [{ champ: 1 }] }, { status: 400 }),
    ],
    ["un 400 à la liste vide", () => HttpResponse.json({ erreurs: [] }, { status: 400 })],
    ["un 500", () => new HttpResponse("panne", { status: 500 })],
    ["un 502 de nginx", () => HttpResponse.html("<html>Bad Gateway</html>", { status: 502 })],
    ["un 201 sans numéro", () => HttpResponse.json({}, { status: 201 })],
    ["un 201 au corps HTML", () => HttpResponse.html("<html>", { status: 201 })],
    ["un réseau coupé", () => HttpResponse.error()],
  ])("traduit %s en panne", async (_cas, reponse) => {
    server.use(http.post(DOSSIERS, reponse));

    await expect(deposer()).resolves.toEqual({ issue: "panne" });
  });

  it("abandonne après le délai maximal et répond « panne »", async () => {
    server.use(
      http.post(DOSSIERS, async () => {
        await delay("infinite");
        return HttpResponse.json({ numero: "OCR-2026-000042" }, { status: 201 });
      }),
    );
    const depot = new HttpDepotDossier(BACKEND, { delaiMaximalMs: 50 });

    await expect(depot.deposer(IDENTITE_DE_TEST, fichierDeTest())).resolves.toEqual({
      issue: "panne",
    });
  });

  it("laisse 30 s à l'envoi, assez pour 10 Mo sur une connexion lente", () => {
    expect(DELAI_MAXIMAL_DEPOT_MS).toBe(30_000);
  });
});

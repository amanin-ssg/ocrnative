// @vitest-environment node
import { delay, http, HttpResponse, type JsonBodyType } from "msw";
import { setupServer } from "msw/node";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import {
  DETAIL_AVEC_ECARTS,
  detailAttendu,
} from "../../../test/contrats/consultationDossierContract";
import {
  DEMANDE_ECARTS,
  DETAIL_ECARTS_VALIDE,
  ECHANGES_DE_LA_VALIDATION,
  verifierContratValidationDossier,
} from "../../../test/contrats/validationDossierContract";
import { DELAI_MAXIMAL_VALIDATION_MS, HttpValidationDossier } from "./HttpValidationDossier";

const BACKEND = "http://backend.test";
const VALIDATION = `${BACKEND}/api/agent/dossiers/:numero/validation`;
const NUMERO = DETAIL_AVEC_ECARTS.numero;

const server = setupServer();
beforeAll(() => server.listen({ onUnhandledFrame: "error" }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

const repondre = (status: number, corps: unknown) =>
  server.use(http.post(VALIDATION, () => HttpResponse.json(corps as JsonBodyType, { status })));

const valider = () => new HttpValidationDossier(BACKEND).valider(NUMERO, DEMANDE_ECARTS);

const erreur = (champ: string, code: string) => ({ erreurs: [{ champ, code }] });

verifierContratValidationDossier("L'adaptateur HTTP", (_numero, resultat) => {
  server.use(
    http.post(VALIDATION, () => {
      switch (resultat.issue) {
        case "valide":
          return HttpResponse.json(resultat.dossier);
        case "refusee":
          return HttpResponse.json({ erreurs: resultat.erreurs }, { status: 400 });
        case "dejaValide":
          return HttpResponse.json(erreur("statut", "DOSSIER_DEJA_VALIDE"), { status: 409 });
        case "nonValidable":
          return HttpResponse.json(erreur("statut", "DOSSIER_NON_VALIDABLE"), { status: 409 });
        case "inconnu":
          return HttpResponse.json(erreur("numero", "DOSSIER_INCONNU"), { status: 404 });
        case "panne":
          return HttpResponse.error();
      }
    }),
  );
  return new HttpValidationDossier(BACKEND);
});

/** Issue attendue de l'adaptateur pour une réponse du contrat. */
function issueAttendue(statut: number, corps: unknown) {
  const code = (corps as { erreurs?: { code: string }[] }).erreurs?.[0]?.code;
  if (statut === 200) return { issue: "valide", dossier: detailAttendu(corps) };
  if (statut === 404) return { issue: "inconnu" };
  if (statut === 409)
    return { issue: code === "DOSSIER_DEJA_VALIDE" ? "dejaValide" : "nonValidable" };
  const erreurs = (corps as { erreurs?: unknown }).erreurs;
  return erreurs === undefined ? { issue: "panne" } : { issue: "refusee", erreurs };
}

describe("HttpValidationDossier : POST /api/agent/dossiers/{numero}/validation", () => {
  it.each(ECHANGES_DE_LA_VALIDATION.map((e) => [e.cas, e] as const))(
    "rejoue l'échange « %s » du contrat partagé avec le backend",
    async (_cas, echange) => {
      let chemin = "";
      let envoye: unknown;
      server.use(
        http.post(VALIDATION, async ({ request }) => {
          chemin = new URL(request.url).pathname;
          envoye = await request.json();
          return HttpResponse.json(echange.corps as JsonBodyType, { status: echange.statut });
        }),
      );
      const numero = echange.requete.split("/").at(-2) ?? "";

      const resultat = await new HttpValidationDossier(BACKEND).valider(
        numero,
        echange.corpsRequete,
      );

      expect(echange.methode).toBe("POST");
      expect(chemin).toBe(echange.requete);
      expect(envoye).toEqual(echange.corpsRequete);
      expect(resultat).toEqual(issueAttendue(echange.statut, echange.corps));
    },
  );

  it("envoie la décision en JSON, numéro encodé, correction seulement si corrigé", async () => {
    let requete: Request | undefined;
    let corps: unknown;
    server.use(
      http.post(VALIDATION, async ({ request }) => {
        requete = request;
        corps = await request.json();
        return HttpResponse.json(DETAIL_ECARTS_VALIDE);
      }),
    );

    await valider();

    expect(new URL(requete?.url ?? "").pathname).toBe(
      "/api/agent/dossiers/OCR-2026-000003/validation",
    );
    expect(requete?.headers.get("Content-Type")).toBe("application/json");
    expect(requete?.headers.get("Accept")).toBe("application/json");
    expect(corps).toEqual({
      champs: [
        { champ: "prenoms", retenue: "SAISIE" },
        { champ: "lieuDeNaissance", retenue: "CORRECTION", correction: "Lyon 3e (69)" },
        { champ: "numeroDocument", retenue: "LECTURE" },
      ],
      controleManuelAtteste: false,
    });
  });

  it.each<[string, number, unknown]>([
    ["un 400 sans erreur par champ (corps mal formé)", 400, { message: "Requête mal formée" }],
    ["un 400 avec une liste vide", 400, { erreurs: [] }],
    ["un 409 d'un autre code", 409, erreur("statut", "AUTRE")],
    ["un 404 sans DOSSIER_INCONNU", 404, { message: "introuvable" }],
    ["un 500", 500, { message: "erreur" }],
    ["un 200 hors contrat", 200, { ...DETAIL_ECARTS_VALIDE, valideLe: null }],
    ["un 200 non validé", 200, DETAIL_AVEC_ECARTS],
    ["un 200 d'un autre dossier", 200, { ...DETAIL_ECARTS_VALIDE, numero: "OCR-2026-000005" }],
  ])("traduit %s en panne", async (_cas, status, corps) => {
    repondre(status, corps);

    await expect(valider()).resolves.toEqual({ issue: "panne" });
  });

  it("ne garde que les erreurs bien formées du 400", async () => {
    repondre(400, { erreurs: [{ champ: "prenoms", code: "CHOIX_OBLIGATOIRE", autre: 1 }] });

    await expect(valider()).resolves.toEqual({
      issue: "refusee",
      erreurs: [{ champ: "prenoms", code: "CHOIX_OBLIGATOIRE" }],
    });
  });

  it("abandonne au-delà du délai maximal et renvoie une panne", async () => {
    server.use(
      http.post(VALIDATION, async () => {
        await delay("infinite");
        return HttpResponse.json({});
      }),
    );

    const resultat = new HttpValidationDossier(BACKEND, { delaiMaximalMs: 50 }).valider(
      NUMERO,
      DEMANDE_ECARTS,
    );

    await expect(resultat).resolves.toEqual({ issue: "panne" });
  });

  it("attend 30 s au plus par défaut, comme le dépôt", () => {
    expect(DELAI_MAXIMAL_VALIDATION_MS).toBe(30_000);
  });
});

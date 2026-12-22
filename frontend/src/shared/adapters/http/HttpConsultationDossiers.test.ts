// @vitest-environment node
import { delay, http, HttpResponse, type JsonBodyType } from "msw";
import { setupServer } from "msw/node";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import type { ResultatConsultation, ResumeDossier } from "../../dossiers/ConsultationDossiers";
import {
  DOSSIERS_DU_CONTRAT,
  ECHANGES_DU_CONTRAT,
  verifierContratConsultationDossiers,
} from "../../../test/contrats/consultationDossiersContract";
import {
  DELAI_MAXIMAL_CONSULTATION_MS,
  HttpConsultationDossiers,
} from "./HttpConsultationDossiers";

const BACKEND = "http://backend.test";
const DOSSIERS = `${BACKEND}/api/agent/dossiers`;

const VALIDE_APRES_ECARTS: ResumeDossier = {
  numero: "OCR-2026-000005",
  deposeLe: "2026-12-19",
  statut: "VALIDE",
  champsEnErreur: 3,
  causeEchec: null,
};
const VALIDE_APRES_ECHEC: ResumeDossier = {
  numero: "OCR-2026-000006",
  deposeLe: "2026-12-18",
  statut: "VALIDE",
  champsEnErreur: null,
  causeEchec: "DOCUMENT_NON_RECONNU",
};

const server = setupServer();
beforeAll(() => server.listen({ onUnhandledFrame: "error" }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

const repondre = (status: number, corps: unknown) =>
  server.use(http.get(DOSSIERS, () => HttpResponse.json(corps as JsonBodyType, { status })));

verifierContratConsultationDossiers("L'adaptateur HTTP", (resultat) => {
  server.use(
    http.get(DOSSIERS, () =>
      resultat.issue === "liste" ? HttpResponse.json(resultat.dossiers) : HttpResponse.error(),
    ),
  );
  return new HttpConsultationDossiers(BACKEND);
});

describe("HttpConsultationDossiers : GET /api/agent/dossiers", () => {
  it.each(
    ECHANGES_DU_CONTRAT.filter((e) => e.statut === 200 && !e.requete.includes("?")).map(
      (e) => [e.cas, e] as const,
    ),
  )("lit la réponse « %s » du contrat partagé avec le backend", async (_cas, echange) => {
    let demande: URL | undefined;
    let accept: string | null = null;
    server.use(
      http.get(DOSSIERS, ({ request }) => {
        demande = new URL(request.url);
        accept = request.headers.get("Accept");
        return HttpResponse.json(echange.corps as JsonBodyType, { status: echange.statut });
      }),
    );

    await expect(new HttpConsultationDossiers(BACKEND).lister()).resolves.toEqual({
      issue: "liste",
      dossiers: echange.corps,
    });
    expect(`${demande?.pathname ?? ""}${demande?.search ?? ""}`).toBe(echange.requete);
    expect(accept).toBe("application/json");
  });

  it("demande le filtre à l'API : échange « filtre sur un statut » du contrat", async () => {
    const echange = ECHANGES_DU_CONTRAT.find((e) => e.cas === "filtre sur un statut");
    let demande: URL | undefined;
    server.use(
      http.get(DOSSIERS, ({ request }) => {
        demande = new URL(request.url);
        return HttpResponse.json(echange?.corps as JsonBodyType);
      }),
    );

    await expect(new HttpConsultationDossiers(BACKEND).lister("OCR_ECHEC")).resolves.toEqual({
      issue: "liste",
      dossiers: echange?.corps,
    });
    expect(`${demande?.pathname ?? ""}${demande?.search ?? ""}`).toBe(echange?.requete);
  });

  it("traduit le 400 du contrat (statut inconnu) en panne", async () => {
    const echange = ECHANGES_DU_CONTRAT.find((e) => e.statut === 400);
    repondre(400, echange?.corps);

    await expect(new HttpConsultationDossiers(BACKEND).lister()).resolves.toEqual({
      issue: "panne",
    });
  });

  it.each([500, 502, 503])("traduit une erreur %i en panne", async (status) => {
    repondre(status, { message: "erreur" });

    await expect(new HttpConsultationDossiers(BACKEND).lister()).resolves.toEqual({
      issue: "panne",
    });
  });

  it.each<[string, unknown]>([
    ["un corps qui n'est pas un tableau", { dossiers: [] }],
    ["un statut inconnu", [{ ...DOSSIERS_DU_CONTRAT[0], statut: "REJETE" }]],
    ["une cause inconnue", [{ ...DOSSIERS_DU_CONTRAT[3], causeEchec: "AUTRE" }]],
    ["un numéro absent", [{ ...DOSSIERS_DU_CONTRAT[0], numero: undefined }]],
    ["une date mal formée", [{ ...DOSSIERS_DU_CONTRAT[0], deposeLe: "20/12/2026" }]],
    ["un nombre d'erreurs négatif", [{ ...DOSSIERS_DU_CONTRAT[1], champsEnErreur: -1 }]],
    ["un nombre d'erreurs décimal", [{ ...DOSSIERS_DU_CONTRAT[1], champsEnErreur: 1.5 }]],
    ["plus de 6 champs en erreur", [{ ...DOSSIERS_DU_CONTRAT[1], champsEnErreur: 7 }]],
    [
      "des champs en erreur hors lecture terminée",
      [{ ...DOSSIERS_DU_CONTRAT[0], champsEnErreur: 0 }],
    ],
    ["une cause hors échec", [{ ...DOSSIERS_DU_CONTRAT[1], causeEchec: "DELAI_DEPASSE" }]],
    [
      "un dossier validé avec une cause et des champs en erreur",
      [{ ...VALIDE_APRES_ECARTS, causeEchec: "DELAI_DEPASSE" }],
    ],
    [
      "un dossier validé sans cause ni champs en erreur",
      [{ ...VALIDE_APRES_ECHEC, causeEchec: null }],
    ],
  ])("traduit une réponse hors contrat (%s) en panne", async (_cas, corps) => {
    repondre(200, corps);

    await expect(new HttpConsultationDossiers(BACKEND).lister()).resolves.toEqual({
      issue: "panne",
    });
  });

  it("traduit un corps qui n'est pas du JSON en panne", async () => {
    server.use(http.get(DOSSIERS, () => new HttpResponse("<html></html>", { status: 200 })));

    await expect(new HttpConsultationDossiers(BACKEND).lister()).resolves.toEqual({
      issue: "panne",
    });
  });

  it("rend les dossiers validés, qui gardent leurs écarts ou leur cause d'échec (#137)", async () => {
    repondre(200, [VALIDE_APRES_ECARTS, VALIDE_APRES_ECHEC]);

    await expect(new HttpConsultationDossiers(BACKEND).lister()).resolves.toEqual({
      issue: "liste",
      dossiers: [VALIDE_APRES_ECARTS, VALIDE_APRES_ECHEC],
    });
  });

  it("ne garde que les champs du contrat", async () => {
    repondre(200, [{ ...DOSSIERS_DU_CONTRAT[0], nom: "DUPONT" }]);

    const resultat: ResultatConsultation = await new HttpConsultationDossiers(BACKEND).lister();

    expect(resultat).toEqual({ issue: "liste", dossiers: [DOSSIERS_DU_CONTRAT[0]] });
  });

  it("abandonne au-delà du délai maximal et renvoie une panne", async () => {
    server.use(
      http.get(DOSSIERS, async () => {
        await delay("infinite");
        return HttpResponse.json([]);
      }),
    );

    await expect(
      new HttpConsultationDossiers(BACKEND, { delaiMaximalMs: 50 }).lister(),
    ).resolves.toEqual({ issue: "panne" });
  });

  it("attend 10 s au plus par défaut", () => {
    expect(DELAI_MAXIMAL_CONSULTATION_MS).toBe(10_000);
  });
});

// @vitest-environment node
import { delay, http, HttpResponse, type JsonBodyType } from "msw";
import { setupServer } from "msw/node";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import {
  DETAIL_AVEC_ECARTS,
  DETAIL_EN_ATTENTE,
  DETAIL_EN_ECHEC,
  DETAIL_SANS_ECART,
  DETAIL_VALIDE,
  DETAIL_VALIDE_APRES_ECHEC,
  detailAttendu,
  ECHANGES_DU_DETAIL,
  OCTETS_PNG,
  verifierContratConsultationDossier,
  verifierContratDocumentDuDossier,
} from "../../../test/contrats/consultationDossierContract";
import type { DetailDossier } from "../../dossiers/ConsultationDossier";
import {
  DELAI_MAXIMAL_DETAIL_MS,
  DELAI_MAXIMAL_DOCUMENT_MS,
  HttpConsultationDossier,
} from "./HttpConsultationDossier";

const BACKEND = "http://backend.test";
const DETAIL = `${BACKEND}/api/agent/dossiers/:numero`;

const server = setupServer();
beforeAll(() => server.listen({ onUnhandledFrame: "error" }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

const repondre = (status: number, corps: unknown) =>
  server.use(http.get(DETAIL, () => HttpResponse.json(corps as JsonBodyType, { status })));

const consulter = (numero = DETAIL_AVEC_ECARTS.numero) =>
  new HttpConsultationDossier(BACKEND).consulter(numero);

verifierContratConsultationDossier("L'adaptateur HTTP", (_numero, resultat) => {
  server.use(
    http.get(DETAIL, () => {
      switch (resultat.issue) {
        case "detail":
          return HttpResponse.json(resultat.dossier);
        case "inconnu":
          return HttpResponse.json(
            { erreurs: [{ champ: "numero", code: "DOSSIER_INCONNU" }] },
            { status: 404 },
          );
        case "panne":
          return HttpResponse.error();
      }
    }),
  );
  return new HttpConsultationDossier(BACKEND);
});

describe("HttpConsultationDossier : GET /api/agent/dossiers/{numero}", () => {
  it.each(ECHANGES_DU_DETAIL.map((e) => [e.cas, e] as const))(
    "rejoue l'échange « %s » du contrat partagé avec le backend",
    async (_cas, echange) => {
      let demande: URL | undefined;
      let accept: string | null = null;
      server.use(
        http.get(DETAIL, ({ request }) => {
          demande = new URL(request.url);
          accept = request.headers.get("Accept");
          return HttpResponse.json(echange.corps as JsonBodyType, { status: echange.statut });
        }),
      );
      const numero = echange.requete.split("/").at(-1) ?? "";

      const resultat = await consulter(numero);

      expect(demande?.pathname).toBe(echange.requete);
      expect(accept).toBe("application/json");
      expect(resultat).toEqual(
        echange.statut === 200
          ? { issue: "detail", dossier: detailAttendu(echange.corps) }
          : { issue: "inconnu" },
      );
    },
  );

  it("encode le numéro dans l'adresse", async () => {
    let chemin = "";
    server.use(
      http.get(`${BACKEND}/api/agent/dossiers/*`, ({ request }) => {
        chemin = new URL(request.url).pathname;
        return HttpResponse.json({}, { status: 404 });
      }),
    );

    await consulter("OCR/../x");

    expect(chemin).toBe("/api/agent/dossiers/OCR%2F..%2Fx");
  });

  it("traduit un 404 sans le code DOSSIER_INCONNU en panne", async () => {
    repondre(404, { message: "introuvable" });

    await expect(consulter()).resolves.toEqual({ issue: "panne" });
  });

  it.each([400, 500, 503])("traduit une erreur %i en panne", async (status) => {
    repondre(status, { message: "erreur" });

    await expect(consulter()).resolves.toEqual({ issue: "panne" });
  });

  const champs = DETAIL_AVEC_ECARTS.champs;
  it.each<[string, DetailDossier]>([
    ["un statut inconnu", { ...DETAIL_AVEC_ECARTS, statut: "REJETE" as never }],
    ["un type de pièce inconnu", { ...DETAIL_AVEC_ECARTS, typePiece: "GIF" as never }],
    ["une date de dépôt mal formée", { ...DETAIL_AVEC_ECARTS, deposeLe: "19/12/2026" }],
    ["5 champs", { ...DETAIL_AVEC_ECARTS, champs: champs.slice(0, 5) }],
    ["des champs dans le désordre", { ...DETAIL_AVEC_ECARTS, champs: [...champs].reverse() }],
    ["un nombre d'erreurs faux", { ...DETAIL_AVEC_ECARTS, champsEnErreur: 2 }],
    [
      "un écart sans motif",
      {
        ...DETAIL_AVEC_ECARTS,
        champs: champs.map((c) => (c.champ === "prenoms" ? { ...c, motif: null } : c)),
      },
    ],
    [
      "un conforme avec motif",
      {
        ...DETAIL_AVEC_ECARTS,
        champs: champs.map((c) =>
          c.champ === "nomDeNaissance" ? { ...c, motif: "VALEURS_DIFFERENTES" as const } : c,
        ),
      },
    ],
    [
      "un motif inconnu",
      {
        ...DETAIL_AVEC_ECARTS,
        champs: champs.map((c) => (c.champ === "prenoms" ? { ...c, motif: "AUTRE" as never } : c)),
      },
    ],
    [
      "une comparaison sans verdict",
      {
        ...DETAIL_AVEC_ECARTS,
        champs: champs.map((c) => (c.champ === "prenoms" ? { ...c, verdict: null } : c)),
      },
    ],
    [
      "un dossier non comparé avec un verdict",
      {
        ...DETAIL_EN_ATTENTE,
        champs: DETAIL_EN_ATTENTE.champs.map((c, i) =>
          i === 0 ? { ...c, verdict: "CONFORME" as const } : c,
        ),
      },
    ],
    [
      "un dossier non comparé avec un nombre d'erreurs",
      { ...DETAIL_EN_ATTENTE, champsEnErreur: 0 },
    ],
    ["une comparaison hors lecture terminée", { ...DETAIL_AVEC_ECARTS, statut: "OCR_EN_COURS" }],
    ["une cause hors échec", { ...DETAIL_AVEC_ECARTS, causeEchec: "DELAI_DEPASSE" }],
    ["une cause inconnue", { ...DETAIL_EN_ECHEC, causeEchec: "AUTRE" as never }],
    ["un échec sans cause", { ...DETAIL_EN_ECHEC, causeEchec: null }],
    ["un dossier validé sans date de validation", { ...DETAIL_VALIDE, valideLe: null }],
    ["une date de validation mal formée", { ...DETAIL_VALIDE, valideLe: "22/12/2026" }],
    [
      "une date de validation hors validation",
      { ...DETAIL_AVEC_ECARTS, valideLe: "2026-12-22T13:05:00Z" },
    ],
    [
      "un dossier validé sans valeur retenue",
      {
        ...DETAIL_VALIDE,
        champs: DETAIL_VALIDE.champs.map((c, i) => (i === 0 ? { ...c, valeurRetenue: null } : c)),
      },
    ],
    [
      "une origine inconnue",
      {
        ...DETAIL_VALIDE,
        champs: DETAIL_VALIDE.champs.map((c, i) => (i === 0 ? { ...c, origine: "AUTRE" as never } : c)),
      },
    ],
    [
      "une lecture retenue alors que rien n'a été lu",
      {
        ...DETAIL_VALIDE_APRES_ECHEC,
        champs: DETAIL_VALIDE_APRES_ECHEC.champs.map((c, i) =>
          i === 0 ? { ...c, origine: "LECTURE" as const } : c,
        ),
      },
    ],
    [
      "une valeur retenue hors validation",
      {
        ...DETAIL_AVEC_ECARTS,
        champs: champs.map((c, i) => (i === 0 ? { ...c, valeurRetenue: "Dupont" } : c)),
      },
    ],
    [
      "un dossier validé sans cause ni comparaison",
      { ...DETAIL_VALIDE_APRES_ECHEC, causeEchec: null },
    ],
    [
      "un dossier validé comparé avec une cause",
      { ...DETAIL_VALIDE, causeEchec: "DELAI_DEPASSE" },
    ],
    [
      "une saisie absente",
      {
        ...DETAIL_AVEC_ECARTS,
        champs: champs.map((c, i) => (i === 0 ? { ...c, valeurSaisie: null as never } : c)),
      },
    ],
  ])("traduit une réponse hors contrat (%s) en panne", async (_cas, corps) => {
    // Le numéro demandé est celui de la réponse : seul le défaut annoncé est en cause.
    repondre(200, corps);

    await expect(consulter(corps.numero)).resolves.toEqual({ issue: "panne" });
  });

  it("traduit en panne la réponse d'un autre dossier que celui demandé", async () => {
    repondre(200, { ...DETAIL_SANS_ECART });

    await expect(consulter(DETAIL_AVEC_ECARTS.numero)).resolves.toEqual({ issue: "panne" });
  });

  it.each([
    ["validé après écarts", DETAIL_VALIDE],
    ["validé après un échec de lecture", DETAIL_VALIDE_APRES_ECHEC],
  ])("rend un dossier %s, avec ses valeurs retenues (#135)", async (_cas, dossier) => {
    repondre(200, dossier);

    await expect(consulter(dossier.numero)).resolves.toEqual({ issue: "detail", dossier });
  });

  it("ne garde que les champs du contrat", async () => {
    repondre(200, { ...DETAIL_AVEC_ECARTS, inattendu: 1 });

    await expect(consulter()).resolves.toEqual({ issue: "detail", dossier: DETAIL_AVEC_ECARTS });
  });

  it("traduit un corps qui n'est pas du JSON en panne", async () => {
    server.use(http.get(DETAIL, () => new HttpResponse("<html></html>", { status: 200 })));

    await expect(consulter()).resolves.toEqual({ issue: "panne" });
  });

  it("abandonne au-delà du délai maximal et renvoie une panne", async () => {
    server.use(
      http.get(DETAIL, async () => {
        await delay("infinite");
        return HttpResponse.json(DETAIL_AVEC_ECARTS);
      }),
    );

    await expect(
      new HttpConsultationDossier(BACKEND, { delaiMaximalMs: 50 }).consulter(
        DETAIL_AVEC_ECARTS.numero,
      ),
    ).resolves.toEqual({ issue: "panne" });
  });

  it("attend 10 s au plus par défaut", () => {
    expect(DELAI_MAXIMAL_DETAIL_MS).toBe(10_000);
  });
});

const DOCUMENT = `${BACKEND}/api/agent/dossiers/:numero/document`;

const image = (type: string, octets: Uint8Array = OCTETS_PNG) =>
  new HttpResponse(octets, {
    headers: {
      "Content-Type": type,
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
      "Content-Disposition": "inline",
    },
  });

const pieceIntrouvable = () =>
  HttpResponse.json(
    { erreurs: [{ champ: "document", code: "PIECE_INTROUVABLE" }] },
    { status: 404 },
  );

verifierContratDocumentDuDossier("L'adaptateur HTTP", (_numero, resultat) => {
  server.use(
    http.get(DOCUMENT, async () => {
      switch (resultat.issue) {
        case "document":
          return image(resultat.image.type, new Uint8Array(await resultat.image.arrayBuffer()));
        case "introuvable":
          return pieceIntrouvable();
        case "panne":
          return HttpResponse.error();
      }
    }),
  );
  return new HttpConsultationDossier(BACKEND);
});

describe("HttpConsultationDossier : GET /api/agent/dossiers/{numero}/document (US-11.3)", () => {
  const documentDe = (numero = DETAIL_AVEC_ECARTS.numero, options = {}) =>
    new HttpConsultationDossier(BACKEND, options).document(numero);

  it("demande une image pour le numéro encodé, et rend ses octets tels quels", async () => {
    let demande: Request | undefined;
    server.use(
      http.get(DOCUMENT, ({ request }) => {
        demande = request;
        return image("image/jpeg");
      }),
    );

    const resultat = await documentDe("OCR-2026-000002");

    expect(new URL(demande?.url ?? "").pathname).toBe(
      "/api/agent/dossiers/OCR-2026-000002/document",
    );
    // Le JSON reste accepté, en dernier : les 404 du contrat sont en JSON (sinon 406).
    expect(demande?.headers.get("Accept")).toBe("image/png, image/jpeg, application/json;q=0.1");
    if (resultat.issue !== "document") throw new Error(`Issue inattendue : ${resultat.issue}`);
    expect(resultat.image.type).toBe("image/jpeg");
    expect(new Uint8Array(await resultat.image.arrayBuffer())).toEqual(OCTETS_PNG);
  });

  it.each([
    ["un autre type que JPEG ou PNG", () => image("application/pdf")],
    ["du HTML", () => image("text/html")],
    [
      "un 404 pour un dossier inconnu",
      () =>
        HttpResponse.json(
          { erreurs: [{ champ: "numero", code: "DOSSIER_INCONNU" }] },
          { status: 404 },
        ),
    ],
    ["un 404 sans corps du contrat", () => new HttpResponse("Not Found", { status: 404 })],
    ["un rendu impossible (500)", () => HttpResponse.json({}, { status: 500 })],
    ["un service indisponible (503)", () => new HttpResponse(null, { status: 503 })],
    ["un réseau coupé", () => HttpResponse.error()],
  ])("traduit %s en panne", async (_cas, reponse) => {
    server.use(http.get(DOCUMENT, reponse));

    await expect(documentDe()).resolves.toEqual({ issue: "panne" });
  });

  it("abandonne au-delà du délai maximal", async () => {
    server.use(
      http.get(DOCUMENT, async () => {
        await delay(200);
        return image("image/png");
      }),
    );

    await expect(
      documentDe(DETAIL_AVEC_ECARTS.numero, { delaiMaximalDocumentMs: 50 }),
    ).resolves.toEqual({ issue: "panne" });
  });

  it("laisse 30 s par défaut au document, plus lourd que le détail", () => {
    expect(DELAI_MAXIMAL_DOCUMENT_MS).toBe(30_000);
  });
});

import { delay, http, HttpResponse } from "msw";
import { setupServer } from "msw/node";
import { afterAll, afterEach, beforeAll, describe, expect, it } from "vitest";
import type { EtatService } from "../../backend/BackendGateway";
import { verifierContratBackendGateway } from "../../../test/contrats/backendGatewayContract";
import { DELAI_MAXIMAL_SANTE_MS, HttpBackendGateway } from "./HttpBackendGateway";

const BACKEND = "http://backend.test";
const SANTE = `${BACKEND}/actuator/health`;

const server = setupServer();
beforeAll(() => server.listen({ onUnhandledFrame: "error" }));
afterEach(() => server.resetHandlers());
afterAll(() => server.close());

const reponseActuator: Record<EtatService, () => Response> = {
  disponible: () => HttpResponse.json({ status: "UP" }),
  indisponible: () => HttpResponse.json({ status: "DOWN" }, { status: 503 }),
  injoignable: () => HttpResponse.error(),
};

verifierContratBackendGateway("L'adaptateur HTTP", (etat) => {
  server.use(http.get(SANTE, reponseActuator[etat]));
  return new HttpBackendGateway(BACKEND);
});

describe("HttpBackendGateway : traduction des réponses de /actuator/health", () => {
  const gateway = new HttpBackendGateway(BACKEND);

  it("interroge /actuator/health sous l'adresse de base", async () => {
    let appele = "";
    server.use(
      http.get(SANTE, ({ request }) => {
        appele = request.url;
        return HttpResponse.json({ status: "UP" });
      }),
    );

    await gateway.etatDuService();

    expect(appele).toBe(SANTE);
  });

  it.each([
    ["une erreur 500 sans corps JSON", () => new HttpResponse("panne", { status: 500 })],
    [
      "un statut OUT_OF_SERVICE",
      () => HttpResponse.json({ status: "OUT_OF_SERVICE" }, { status: 503 }),
    ],
    ["un 200 dont le corps n'est pas JSON", () => new HttpResponse("<html>", { status: 200 })],
    ["un 200 sans statut UP", () => HttpResponse.json({ status: "UNKNOWN" })],
  ])("traduit %s en « indisponible »", async (_cas, reponse) => {
    server.use(http.get(SANTE, reponse));

    await expect(gateway.etatDuService()).resolves.toBe("indisponible");
  });
});

describe("HttpBackendGateway : backend qui ne répond pas", () => {
  it("abandonne après le délai maximal et répond « injoignable »", async () => {
    server.use(
      http.get(SANTE, async () => {
        await delay("infinite");
        return HttpResponse.json({ status: "UP" });
      }),
    );
    const gateway = new HttpBackendGateway(BACKEND, { delaiMaximalMs: 50 });

    await expect(gateway.etatDuService()).resolves.toBe("injoignable");
  });

  it("laisse nginx répondre en premier (504, donc « indisponible ») et reste sous le seuil de 5 s de #35", () => {
    // proxy_read_timeout de /actuator/health dans nginx/default.conf.template
    const NGINX_READ_TIMEOUT_SANTE_MS = 3_000;
    const SEUIL_ANOMALIE_35_MS = 5_000;

    expect(DELAI_MAXIMAL_SANTE_MS).toBeGreaterThan(NGINX_READ_TIMEOUT_SANTE_MS);
    expect(DELAI_MAXIMAL_SANTE_MS).toBeLessThan(SEUIL_ANOMALIE_35_MS);
  });
});

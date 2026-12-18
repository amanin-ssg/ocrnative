import type { BackendGateway, EtatService } from "../../backend/BackendGateway";

/**
 * Délai maximal de l'appel de santé : au-delà, le service est annoncé injoignable
 * plutôt que de laisser l'usager sans réponse (#35, seuil de 5 s).
 */
export const DELAI_MAXIMAL_SANTE_MS = 4_000;

interface Options {
  readonly delaiMaximalMs?: number;
}

/**
 * Adaptateur HTTP du port, seul endroit autorisé à appeler `fetch`.
 * Les adresses sont relatives à `baseUrl` : en développement, le proxy Vite
 * transmet `/api` et `/actuator` au backend (pas de CORS).
 */
export class HttpBackendGateway implements BackendGateway {
  private readonly baseUrl: string;
  private readonly delaiMaximalMs: number;

  constructor(
    baseUrl: string = document.baseURI,
    { delaiMaximalMs = DELAI_MAXIMAL_SANTE_MS }: Options = {},
  ) {
    this.baseUrl = baseUrl;
    this.delaiMaximalMs = delaiMaximalMs;
  }

  async etatDuService(): Promise<EtatService> {
    let reponse: Response;
    try {
      reponse = await fetch(new URL("/actuator/health", this.baseUrl), {
        headers: { Accept: "application/json" },
        signal: AbortSignal.timeout(this.delaiMaximalMs),
      });
    } catch {
      return "injoignable";
    }
    return (await statutActuator(reponse)) === "UP" ? "disponible" : "indisponible";
  }
}

async function statutActuator(reponse: Response): Promise<unknown> {
  if (!reponse.ok) {
    return undefined;
  }
  try {
    const corps: unknown = await reponse.json();
    return typeof corps === "object" && corps !== null && "status" in corps
      ? corps.status
      : undefined;
  } catch {
    return undefined;
  }
}

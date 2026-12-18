import type { BackendGateway, EtatService } from "../../backend/BackendGateway";

/**
 * Adaptateur HTTP du port, seul endroit autorisé à appeler `fetch`.
 * Les adresses sont relatives à `baseUrl` : en développement, le proxy Vite
 * transmet `/api` et `/actuator` au backend (pas de CORS).
 */
export class HttpBackendGateway implements BackendGateway {
  private readonly baseUrl: string;

  constructor(baseUrl: string = document.baseURI) {
    this.baseUrl = baseUrl;
  }

  async etatDuService(): Promise<EtatService> {
    let reponse: Response;
    try {
      reponse = await fetch(new URL("/actuator/health", this.baseUrl), {
        headers: { Accept: "application/json" },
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

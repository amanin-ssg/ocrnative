import type { BackendGateway, EtatService } from "../../backend/BackendGateway";

/** Adaptateur HTTP du port, seul endroit autorisé à appeler `fetch`. */
export class HttpBackendGateway implements BackendGateway {
  private readonly baseUrl: string;

  constructor(baseUrl: string = document.baseURI) {
    this.baseUrl = baseUrl;
  }

  etatDuService(): Promise<EtatService> {
    throw new Error(`À implémenter (US-3.4) : ${this.baseUrl}`);
  }
}

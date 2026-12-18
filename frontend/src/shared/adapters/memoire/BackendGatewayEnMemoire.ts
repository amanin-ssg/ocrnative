import type { BackendGateway, EtatService } from "../../backend/BackendGateway";

/** Faux en mémoire du port, pour les tests de composants. */
export class BackendGatewayEnMemoire implements BackendGateway {
  private readonly etat: EtatService;

  constructor(etat: EtatService = "disponible") {
    this.etat = etat;
  }

  etatDuService(): Promise<EtatService> {
    throw new Error(`À implémenter (US-3.4) : ${this.etat}`);
  }
}

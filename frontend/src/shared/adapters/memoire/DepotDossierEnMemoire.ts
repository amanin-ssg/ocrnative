import type { DepotDossier, IdentiteDeposee, ResultatDepot } from "../../depot/DepotDossier";

/** Faux en mémoire du port, pour les tests de composants : répond le résultat donné. */
export class DepotDossierEnMemoire implements DepotDossier {
  /** Dépôts reçus, dans l'ordre. */
  readonly depots: { identite: IdentiteDeposee; fichier: File }[] = [];
  private resultat: ResultatDepot;
  private attente: Promise<void> = Promise.resolve();

  constructor(resultat: ResultatDepot = { issue: "depose", numero: "OCR-2026-000042" }) {
    this.resultat = resultat;
  }

  /** Change la réponse des dépôts suivants. */
  repondre(resultat: ResultatDepot): void {
    this.resultat = resultat;
  }

  /** Retient les réponses jusqu'à l'appel de la fonction renvoyée (envoi « en cours »). */
  retenir(): () => void {
    let liberer: () => void = () => undefined;
    this.attente = new Promise<void>((resolve) => {
      liberer = resolve;
    });
    return () => {
      liberer();
    };
  }

  async deposer(identite: IdentiteDeposee, fichier: File): Promise<ResultatDepot> {
    this.depots.push({ identite, fichier });
    await this.attente;
    return this.resultat;
  }
}

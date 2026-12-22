import { DETAILS_DU_CONTRAT } from "../../../test/contrats/consultationDossierContract";
import type {
  ConsultationDossier,
  DetailDossier,
  ResultatDetail,
} from "../../dossiers/ConsultationDossier";

/** Faux en mémoire du port : connaît des dossiers par leur numéro ; inconnu sinon. */
export class ConsultationDossierEnMemoire implements ConsultationDossier {
  /** Numéros consultés, dans l'ordre. */
  readonly consultations: string[] = [];
  private readonly dossiers = new Map<string, DetailDossier>();
  private enPanne = false;

  /** Par défaut, les dossiers de docs/contrat-detail-dossier.json. */
  constructor(dossiers: readonly DetailDossier[] = DETAILS_DU_CONTRAT) {
    for (const dossier of dossiers) this.ajouter(dossier);
  }

  /** Ajoute ou remplace un dossier (ex. : sa lecture vient de se terminer). */
  ajouter(dossier: DetailDossier): void {
    this.dossiers.set(dossier.numero, dossier);
  }

  tomberEnPanne(): void {
    this.enPanne = true;
  }

  retablir(): void {
    this.enPanne = false;
  }

  consulter(numero: string): Promise<ResultatDetail> {
    this.consultations.push(numero);
    if (this.enPanne) return Promise.resolve({ issue: "panne" });
    const dossier = this.dossiers.get(numero);
    return Promise.resolve(
      dossier === undefined ? { issue: "inconnu" } : { issue: "detail", dossier },
    );
  }
}

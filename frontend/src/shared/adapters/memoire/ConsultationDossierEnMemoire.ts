import type {
  ConsultationDossier,
  DetailDossier,
  ResultatDetail,
} from "../../dossiers/ConsultationDossier";
export class ConsultationDossierEnMemoire implements ConsultationDossier {
  readonly consultations: string[] = [];
  constructor(_dossiers?: readonly DetailDossier[]) {}
  ajouter(_dossier: DetailDossier): void {}
  tomberEnPanne(): void {}
  retablir(): void {}
  consulter(_numero: string): Promise<ResultatDetail> {
    return Promise.resolve({ issue: "panne" });
  }
}

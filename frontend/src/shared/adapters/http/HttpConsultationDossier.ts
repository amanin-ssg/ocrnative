import type { ConsultationDossier, ResultatDetail } from "../../dossiers/ConsultationDossier";
export const DELAI_MAXIMAL_DETAIL_MS = 0;
export class HttpConsultationDossier implements ConsultationDossier {
  constructor(_baseUrl: string = document.baseURI, _options: { delaiMaximalMs?: number } = {}) {}
  consulter(_numero: string): Promise<ResultatDetail> {
    return Promise.resolve({ issue: "panne" });
  }
}

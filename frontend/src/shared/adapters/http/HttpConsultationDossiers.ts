import type {
  ConsultationDossiers,
  ResultatConsultation,
} from "../../dossiers/ConsultationDossiers";

export const DELAI_MAXIMAL_CONSULTATION_MS = 0;

export class HttpConsultationDossiers implements ConsultationDossiers {
  constructor(_baseUrl: string = document.baseURI, _options: { delaiMaximalMs?: number } = {}) {}
  lister(): Promise<ResultatConsultation> {
    return Promise.resolve({ issue: "panne" });
  }
}

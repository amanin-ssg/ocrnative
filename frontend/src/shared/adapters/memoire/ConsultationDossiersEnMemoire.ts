import type {
  ConsultationDossiers,
  ResultatConsultation,
} from "../../dossiers/ConsultationDossiers";

export class ConsultationDossiersEnMemoire implements ConsultationDossiers {
  consultations = 0;
  constructor(private resultat: ResultatConsultation = { issue: "panne" }) {}
  repondre(resultat: ResultatConsultation): void {
    this.resultat = resultat;
  }
  lister(): Promise<ResultatConsultation> {
    return Promise.resolve({ issue: "panne" });
  }
}

import type {
  ConsultationDossiers,
  ResultatConsultation,
} from "../../dossiers/ConsultationDossiers";

const AUCUN_DOSSIER: ResultatConsultation = { issue: "liste", dossiers: [] };

/** Faux en mémoire du port, pour les tests de composants : répond le résultat donné. */
export class ConsultationDossiersEnMemoire implements ConsultationDossiers {
  /** Nombre de consultations reçues (vérifie l'absence de rafraîchissement automatique). */
  consultations = 0;
  private resultat: ResultatConsultation;

  constructor(resultat: ResultatConsultation = AUCUN_DOSSIER) {
    this.resultat = resultat;
  }

  /** Change la réponse des consultations suivantes. */
  repondre(resultat: ResultatConsultation): void {
    this.resultat = resultat;
  }

  lister(): Promise<ResultatConsultation> {
    this.consultations += 1;
    return Promise.resolve(this.resultat);
  }
}

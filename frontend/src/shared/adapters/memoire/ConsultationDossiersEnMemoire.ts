import type {
  ConsultationDossiers,
  ResultatConsultation,
  StatutDossier,
} from "../../dossiers/ConsultationDossiers";

const AUCUN_DOSSIER: ResultatConsultation = { issue: "liste", dossiers: [] };

/** Faux en mémoire du port, pour les tests de composants : répond le résultat donné. */
export class ConsultationDossiersEnMemoire implements ConsultationDossiers {
  /** Nombre de consultations reçues (vérifie l'absence de rafraîchissement automatique). */
  consultations = 0;
  /** Filtre de chaque consultation, dans l'ordre (`undefined` : tous les statuts). */
  readonly demandes: (StatutDossier | undefined)[] = [];
  private resultat: ResultatConsultation;

  constructor(resultat: ResultatConsultation = AUCUN_DOSSIER) {
    this.resultat = resultat;
  }

  /** Change la réponse des consultations suivantes. */
  repondre(resultat: ResultatConsultation): void {
    this.resultat = resultat;
  }

  /** Filtre comme l'API : seulement les dossiers du statut demandé. */
  lister(statut?: StatutDossier): Promise<ResultatConsultation> {
    this.consultations += 1;
    this.demandes.push(statut);
    const resultat = this.resultat;
    if (statut === undefined || resultat.issue === "panne") return Promise.resolve(resultat);
    return Promise.resolve({
      issue: "liste",
      dossiers: resultat.dossiers.filter((dossier) => dossier.statut === statut),
    });
  }
}

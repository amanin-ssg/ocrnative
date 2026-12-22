import type { DetailDossier, LigneDuDossier } from "../../dossiers/ConsultationDossier";
import type {
  ChampRetenu,
  DemandeDeValidation,
  ResultatValidation,
  ValidationDossier,
} from "../../dossiers/ValidationDossier";
import type { ConsultationDossierEnMemoire } from "./ConsultationDossierEnMemoire";

/**
 * Faux en mémoire du port : valide les dossiers du faux de consultation, comme le backend
 * (statuts, valeurs retenues), sans en rejouer les règles de saisie. `repondre` impose une issue.
 */
export class ValidationDossierEnMemoire implements ValidationDossier {
  /** Envois reçus, dans l'ordre. */
  readonly demandes: { numero: string; demande: DemandeDeValidation }[] = [];
  private readonly consultation: ConsultationDossierEnMemoire;
  private readonly valideLe: string;
  private impose: ResultatValidation | undefined;

  constructor(
    consultation: ConsultationDossierEnMemoire,
    { valideLe = "2026-12-22T13:05:00Z" }: { valideLe?: string } = {},
  ) {
    this.consultation = consultation;
    this.valideLe = valideLe;
  }

  /** Impose l'issue des envois suivants (panne, 409…), jusqu'à `retablir`. */
  repondre(resultat: ResultatValidation): void {
    this.impose = resultat;
  }

  retablir(): void {
    this.impose = undefined;
  }

  valider(numero: string, demande: DemandeDeValidation): Promise<ResultatValidation> {
    this.demandes.push({ numero, demande });
    return Promise.resolve(this.impose ?? this.validerSiPossible(numero, demande));
  }

  private validerSiPossible(numero: string, demande: DemandeDeValidation): ResultatValidation {
    const dossier = this.consultation.dossier(numero);
    if (dossier === undefined) return { issue: "inconnu" };
    if (dossier.statut === "VALIDE") return { issue: "dejaValide" };
    const validable =
      (dossier.statut === "OCR_TERMINE" && dossier.comparee) || dossier.statut === "OCR_ECHEC";
    if (!validable) return { issue: "nonValidable" };
    const valide: DetailDossier = {
      ...dossier,
      statut: "VALIDE",
      valideLe: this.valideLe,
      champs: dossier.champs.map((ligne) =>
        retenir(
          ligne,
          demande.champs.find((c) => c.champ === ligne.champ),
        ),
      ),
    };
    this.consultation.ajouter(valide);
    return { issue: "valide", dossier: valide };
  }
}

/** Valeur retenue d'un champ : la saisie s'il n'est pas tranché. Dates au format jj/mm/aaaa. */
function retenir(ligne: LigneDuDossier, retenu: ChampRetenu | undefined): LigneDuDossier {
  if (retenu === undefined || retenu.retenue === "SAISIE") {
    return { ...ligne, valeurRetenue: ligne.valeurSaisie, origine: "SAISIE" };
  }
  if (retenu.retenue === "LECTURE") {
    return { ...ligne, valeurRetenue: ligne.valeurLue, origine: "LECTURE" };
  }
  const { correction = "" } = retenu;
  const valeur =
    typeof correction === "string"
      ? correction.trim()
      : [correction.jour.padStart(2, "0"), correction.mois.padStart(2, "0"), correction.annee].join(
          "/",
        );
  return { ...ligne, valeurRetenue: valeur, origine: "CORRECTION" };
}

import { DETAILS_DU_CONTRAT, OCTETS_PNG } from "../../../test/contrats/consultationDossierContract";
import type {
  ConsultationDossier,
  DetailDossier,
  ResultatDetail,
  ResultatDocument,
  TypePiece,
} from "../../dossiers/ConsultationDossier";

/** Le backend sert toujours une image : un PDF est rendu en PNG (US-11.3). */
const TYPE_DE_L_IMAGE: Record<TypePiece, string> = {
  JPEG: "image/jpeg",
  PNG: "image/png",
  PDF: "image/png",
};

/** Faux en mémoire du port : connaît des dossiers par leur numéro ; inconnu sinon. */
export class ConsultationDossierEnMemoire implements ConsultationDossier {
  /** Numéros consultés, dans l'ordre. */
  readonly consultations: string[] = [];
  /** Numéros dont le document a été demandé, dans l'ordre. */
  readonly documentsDemandes: string[] = [];
  private readonly dossiers = new Map<string, DetailDossier>();
  private readonly documents = new Map<string, Blob>();
  private enPanne = false;
  private documentsEnPanne = false;

  /** Par défaut, les dossiers de docs/contrat-detail-dossier.json. */
  constructor(dossiers: readonly DetailDossier[] = DETAILS_DU_CONTRAT) {
    for (const dossier of dossiers) this.ajouter(dossier);
  }

  /** Ajoute ou remplace un dossier (ex. : sa lecture vient de se terminer). */
  ajouter(dossier: DetailDossier): void {
    this.dossiers.set(dossier.numero, dossier);
    if (!this.documents.has(dossier.numero)) {
      this.deposerDocument(
        dossier.numero,
        new Blob([OCTETS_PNG], { type: TYPE_DE_L_IMAGE[dossier.typePiece] }),
      );
    }
  }

  /** Le dossier n'existe plus : DOSSIER_INCONNU. */
  retirer(numero: string): void {
    this.dossiers.delete(numero);
  }

  /** Dossier connu sous ce numéro, tel qu'il serait consulté. */
  dossier(numero: string): DetailDossier | undefined {
    return this.dossiers.get(numero);
  }

  /** Remplace l'image servie pour ce dossier. */
  deposerDocument(numero: string, image: Blob): void {
    this.documents.set(numero, image);
  }

  /** La pièce n'est plus dans le stockage : PIECE_INTROUVABLE. */
  perdreDocument(numero: string): void {
    this.documents.delete(numero);
  }

  documentEnPanne(): void {
    this.documentsEnPanne = true;
  }

  retablirDocument(): void {
    this.documentsEnPanne = false;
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

  document(numero: string): Promise<ResultatDocument> {
    this.documentsDemandes.push(numero);
    if (this.documentsEnPanne) return Promise.resolve({ issue: "panne" });
    const image = this.documents.get(numero);
    return Promise.resolve(
      image === undefined ? { issue: "introuvable" } : { issue: "document", image },
    );
  }
}

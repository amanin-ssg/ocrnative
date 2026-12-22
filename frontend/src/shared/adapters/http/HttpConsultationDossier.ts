import type {
  ConsultationDossier,
  ResultatDetail,
  ResultatDocument,
} from "../../dossiers/ConsultationDossier";
import { aLeCode, detailDuContrat } from "./detailDuContrat";

/** Délai maximal de la consultation : au-delà, l'agent voit la panne et peut réessayer. */
export const DELAI_MAXIMAL_DETAIL_MS = 10_000;

/** Délai maximal du document : une image de carte pèse plus que le détail (jusqu'à 10 Mo). */
export const DELAI_MAXIMAL_DOCUMENT_MS = 30_000;

interface Options {
  readonly delaiMaximalMs?: number;
  readonly delaiMaximalDocumentMs?: number;
}

/** Types servis par `GET …/document` : un PDF y est déjà rendu en PNG. */
const TYPES_D_IMAGE = ["image/png", "image/jpeg"];
/** Le JSON reste admis, en dernier : les 404 du contrat en sont (sans lui, le backend répond 406). */
const ACCEPT_DU_DOCUMENT = [...TYPES_D_IMAGE, "application/json;q=0.1"].join(", ");

const PANNE: ResultatDetail = { issue: "panne" };

/**
 * Adaptateur HTTP du port : `GET /api/agent/dossiers/{numero}`
 * (contrat : docs/contrat-detail-dossier.json). Une réponse hors contrat est une panne :
 * l'agent ne voit jamais une comparaison incohérente.
 */
export class HttpConsultationDossier implements ConsultationDossier {
  private readonly baseUrl: string;
  private readonly delaiMaximalMs: number;
  private readonly delaiMaximalDocumentMs: number;

  constructor(
    baseUrl: string = document.baseURI,
    {
      delaiMaximalMs = DELAI_MAXIMAL_DETAIL_MS,
      delaiMaximalDocumentMs = DELAI_MAXIMAL_DOCUMENT_MS,
    }: Options = {},
  ) {
    this.baseUrl = baseUrl;
    this.delaiMaximalMs = delaiMaximalMs;
    this.delaiMaximalDocumentMs = delaiMaximalDocumentMs;
  }

  async consulter(numero: string): Promise<ResultatDetail> {
    const adresse = new URL(`/api/agent/dossiers/${encodeURIComponent(numero)}`, this.baseUrl);
    try {
      const reponse = await fetch(adresse, {
        headers: { Accept: "application/json" },
        signal: AbortSignal.timeout(this.delaiMaximalMs),
      });
      const contenu: unknown = await reponse.json();
      if (reponse.status === 404) {
        return aLeCode(contenu, "DOSSIER_INCONNU") ? { issue: "inconnu" } : PANNE;
      }
      if (reponse.status !== 200) return PANNE;
      const dossier = detailDuContrat(contenu);
      return dossier?.numero === numero ? { issue: "detail", dossier } : PANNE;
    } catch {
      return PANNE;
    }
  }

  async document(numero: string): Promise<ResultatDocument> {
    const adresse = new URL(
      `/api/agent/dossiers/${encodeURIComponent(numero)}/document`,
      this.baseUrl,
    );
    try {
      const reponse = await fetch(adresse, {
        headers: { Accept: ACCEPT_DU_DOCUMENT },
        signal: AbortSignal.timeout(this.delaiMaximalDocumentMs),
      });
      return await documentDeLaReponse(reponse);
    } catch {
      return PANNE_DOCUMENT;
    }
  }
}

/**
 * Pour le contrat : `GET …/document` sert toujours une image (JPEG ou PNG) ; seul un 404
 * PIECE_INTROUVABLE est définitif, tout le reste est une panne que l'agent peut réessayer.
 */
async function documentDeLaReponse(reponse: Response): Promise<ResultatDocument> {
  if (reponse.status === 404) {
    const contenu: unknown = await reponse.json().catch(() => undefined);
    return aLeCode(contenu, "PIECE_INTROUVABLE") ? { issue: "introuvable" } : PANNE_DOCUMENT;
  }
  const type = reponse.headers.get("Content-Type")?.split(";")[0]?.trim() ?? "";
  if (reponse.status !== 200 || !TYPES_D_IMAGE.includes(type)) return PANNE_DOCUMENT;
  return { issue: "document", image: await reponse.blob() };
}

const PANNE_DOCUMENT: ResultatDocument = { issue: "panne" };

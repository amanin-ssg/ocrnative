import type {
  CauseEchec,
  ConsultationDossiers,
  ResultatConsultation,
  ResumeDossier,
  StatutDossier,
} from "../../dossiers/ConsultationDossiers";
import { estStatutDossier } from "../../dossiers/ConsultationDossiers";

/** Délai maximal de la consultation : au-delà, l'agent voit la panne et peut réessayer. */
export const DELAI_MAXIMAL_CONSULTATION_MS = 10_000;

interface Options {
  readonly delaiMaximalMs?: number;
}

const PANNE: ResultatConsultation = { issue: "panne" };

const CAUSES: readonly CauseEchec[] = [
  "DOCUMENT_NON_RECONNU",
  "FOURNISSEUR_INDISPONIBLE",
  "DELAI_DEPASSE",
  "PIECE_INTROUVABLE",
];

/**
 * Adaptateur HTTP du port : `GET /api/agent/dossiers` (contrat : docs/contrat-liste-dossiers.json).
 * Une réponse hors contrat est une panne : l'écran n'affiche jamais une donnée qu'il ne comprend pas.
 */
export class HttpConsultationDossiers implements ConsultationDossiers {
  private readonly baseUrl: string;
  private readonly delaiMaximalMs: number;

  constructor(
    baseUrl: string = document.baseURI,
    { delaiMaximalMs = DELAI_MAXIMAL_CONSULTATION_MS }: Options = {},
  ) {
    this.baseUrl = baseUrl;
    this.delaiMaximalMs = delaiMaximalMs;
  }

  async lister(statut?: StatutDossier): Promise<ResultatConsultation> {
    const adresse = new URL("/api/agent/dossiers", this.baseUrl);
    if (statut !== undefined) adresse.searchParams.set("statut", statut);
    try {
      const reponse = await fetch(adresse, {
        headers: { Accept: "application/json" },
        signal: AbortSignal.timeout(this.delaiMaximalMs),
      });
      if (reponse.status !== 200) return PANNE;
      const contenu: unknown = await reponse.json();
      const dossiers = resumesDuContrat(contenu);
      return dossiers === undefined ? PANNE : { issue: "liste", dossiers };
    } catch {
      return PANNE;
    }
  }
}

/** Résumés du contrat, ou `undefined` si le corps n'est pas ce contrat. */
function resumesDuContrat(contenu: unknown): ResumeDossier[] | undefined {
  if (!Array.isArray(contenu)) return undefined;
  const resumes: ResumeDossier[] = [];
  for (const element of contenu as unknown[]) {
    const resume = resumeDuContrat(element);
    if (resume === undefined) return undefined;
    resumes.push(resume);
  }
  return resumes;
}

function resumeDuContrat(element: unknown): ResumeDossier | undefined {
  if (typeof element !== "object" || element === null) return undefined;
  const { numero, deposeLe, statut, champsEnErreur, causeEchec } = element as Record<
    string,
    unknown
  >;
  if (typeof numero !== "string" || numero === "") return undefined;
  if (typeof deposeLe !== "string" || !/^\d{4}-\d{2}-\d{2}$/.test(deposeLe)) return undefined;
  if (!estStatutDossier(statut)) return undefined;
  if (champsEnErreur !== null && !(Number.isInteger(champsEnErreur) && Number(champsEnErreur) >= 0))
    return undefined;
  if (causeEchec !== null && !CAUSES.includes(causeEchec as CauseEchec)) return undefined;
  return {
    numero,
    deposeLe,
    statut,
    champsEnErreur: champsEnErreur as number | null,
    causeEchec: causeEchec as CauseEchec | null,
  };
}

import type {
  ConsultationDossiers,
  ResultatConsultation,
  ResumeDossier,
  StatutDossier,
} from "../../dossiers/ConsultationDossiers";
import { estCauseEchec, estStatutDossier } from "../../dossiers/ConsultationDossiers";

/** Délai maximal de la consultation : au-delà, l'agent voit la panne et peut réessayer. */
export const DELAI_MAXIMAL_CONSULTATION_MS = 10_000;

interface Options {
  readonly delaiMaximalMs?: number;
}

/** Nombre de champs comparés par dossier (#9). */
const CHAMPS_COMPARES = 6;

const PANNE: ResultatConsultation = { issue: "panne" };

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

function estNombreDErreurs(valeur: unknown): boolean {
  return Number.isInteger(valeur) && Number(valeur) >= 0 && Number(valeur) <= CHAMPS_COMPARES;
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
  // Invariants du résumé côté backend : un nombre d'erreurs (0 à 6) seulement pour une
  // lecture terminée et comparée, une cause seulement pour un échec. Un dossier validé garde
  // l'un ou l'autre, jamais les deux (#12).
  const comparable = statut === "OCR_TERMINE" || statut === "VALIDE";
  if (champsEnErreur !== null && !(comparable && estNombreDErreurs(champsEnErreur)))
    return undefined;
  const sansLecture = statut === "OCR_ECHEC" || statut === "VALIDE";
  if (causeEchec !== null && !(sansLecture && estCauseEchec(causeEchec))) return undefined;
  if (statut === "VALIDE" && (champsEnErreur === null) === (causeEchec === null)) return undefined;
  return {
    numero,
    deposeLe,
    statut,
    champsEnErreur: champsEnErreur as number | null,
    causeEchec,
  };
}

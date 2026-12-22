import {
  CHAMPS_DU_DOSSIER,
  MOTIFS_ECART,
  type ConsultationDossier,
  type DetailDossier,
  type LigneDuDossier,
  type MotifEcart,
  type ResultatDetail,
  type TypePiece,
} from "../../dossiers/ConsultationDossier";
import { estCauseEchec, estStatutDossier } from "../../dossiers/ConsultationDossiers";

/** Délai maximal de la consultation : au-delà, l'agent voit la panne et peut réessayer. */
export const DELAI_MAXIMAL_DETAIL_MS = 10_000;

interface Options {
  readonly delaiMaximalMs?: number;
}

const PANNE: ResultatDetail = { issue: "panne" };
const TYPES_PIECE: readonly TypePiece[] = ["JPEG", "PNG", "PDF"];

/**
 * Adaptateur HTTP du port : `GET /api/agent/dossiers/{numero}`
 * (contrat : docs/contrat-detail-dossier.json). Une réponse hors contrat est une panne :
 * l'agent ne voit jamais une comparaison incohérente.
 */
export class HttpConsultationDossier implements ConsultationDossier {
  private readonly baseUrl: string;
  private readonly delaiMaximalMs: number;

  constructor(
    baseUrl: string = document.baseURI,
    { delaiMaximalMs = DELAI_MAXIMAL_DETAIL_MS }: Options = {},
  ) {
    this.baseUrl = baseUrl;
    this.delaiMaximalMs = delaiMaximalMs;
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
        return estDossierInconnu(contenu) ? { issue: "inconnu" } : PANNE;
      }
      if (reponse.status !== 200) return PANNE;
      const dossier = detailDuContrat(contenu);
      return dossier?.numero === numero ? { issue: "detail", dossier } : PANNE;
    } catch {
      return PANNE;
    }
  }
}

function estObjet(valeur: unknown): valeur is Record<string, unknown> {
  return typeof valeur === "object" && valeur !== null && !Array.isArray(valeur);
}

function estDossierInconnu(contenu: unknown): boolean {
  if (!estObjet(contenu) || !Array.isArray(contenu.erreurs)) return false;
  return (contenu.erreurs as unknown[]).some(
    (erreur) => estObjet(erreur) && erreur.code === "DOSSIER_INCONNU",
  );
}

/** Détail du contrat, ou `undefined` si le corps n'est pas ce contrat ou est incohérent. */
function detailDuContrat(contenu: unknown): DetailDossier | undefined {
  if (!estObjet(contenu)) return undefined;
  const { numero, deposeLe, statut, causeEchec, typePiece, nomDUsage, comparee, champsEnErreur } =
    contenu;
  if (typeof numero !== "string" || numero === "") return undefined;
  if (typeof deposeLe !== "string" || !/^\d{4}-\d{2}-\d{2}$/.test(deposeLe)) return undefined;
  if (!estStatutDossier(statut)) return undefined;
  if (!TYPES_PIECE.includes(typePiece as TypePiece)) return undefined;
  if (nomDUsage !== null && typeof nomDUsage !== "string") return undefined;
  if (typeof comparee !== "boolean") return undefined;
  // Une cause si et seulement si échec ; une comparaison seulement pour une lecture terminée.
  const cause = statut === "OCR_ECHEC" && estCauseEchec(causeEchec) ? causeEchec : null;
  if (statut === "OCR_ECHEC" ? cause === null : causeEchec !== null) return undefined;
  if (comparee && statut !== "OCR_TERMINE") return undefined;
  const champs = lignesDuContrat(contenu.champs, comparee);
  if (champs === undefined) return undefined;
  const ecarts = champs.filter((ligne) => ligne.verdict === "EN_ERREUR").length;
  if (champsEnErreur !== (comparee ? ecarts : null)) return undefined;
  return {
    numero,
    deposeLe,
    statut,
    causeEchec: cause,
    typePiece: typePiece as TypePiece,
    nomDUsage,
    comparee,
    champsEnErreur: champsEnErreur as number | null,
    champs,
  };
}

/** Les 6 lignes, dans l'ordre du formulaire, cohérentes avec `comparee`. */
function lignesDuContrat(champs: unknown, comparee: boolean): LigneDuDossier[] | undefined {
  if (!Array.isArray(champs) || champs.length !== CHAMPS_DU_DOSSIER.length) return undefined;
  const lignes: LigneDuDossier[] = [];
  for (const [rang, element] of (champs as unknown[]).entries()) {
    const ligne = ligneDuContrat(element, comparee);
    if (ligne === undefined || ligne.champ !== CHAMPS_DU_DOSSIER[rang]) return undefined;
    lignes.push(ligne);
  }
  return lignes;
}

function ligneDuContrat(element: unknown, comparee: boolean): LigneDuDossier | undefined {
  if (!estObjet(element)) return undefined;
  const { champ, valeurSaisie, valeurLue, verdict, motif } = element;
  if (typeof valeurSaisie !== "string") return undefined;
  if (valeurLue !== null && typeof valeurLue !== "string") return undefined;
  const ligne = {
    champ: champ as LigneDuDossier["champ"],
    valeurSaisie,
    valeurLue,
  };
  if (!comparee) {
    return valeurLue === null && verdict === null && motif === null
      ? { ...ligne, verdict: null, motif: null }
      : undefined;
  }
  if (verdict === "CONFORME") {
    return motif === null && valeurLue !== null ? { ...ligne, verdict, motif: null } : undefined;
  }
  if (verdict !== "EN_ERREUR" || !MOTIFS_ECART.includes(motif as MotifEcart)) return undefined;
  // Non lu (absent ou illisible) si et seulement si aucune valeur lue (comparaison_champ, #9).
  const nonLu = motif === "NON_LU_ABSENT" || motif === "NON_LU_ILLISIBLE";
  if (nonLu !== (valeurLue === null)) return undefined;
  return { ...ligne, verdict, motif: motif as MotifEcart };
}

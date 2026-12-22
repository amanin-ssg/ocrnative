import {
  CHAMPS_DU_DOSSIER,
  MOTIFS_ECART,
  ORIGINES_VALEUR,
  type OrigineValeur,
  type ConsultationDossier,
  type DetailDossier,
  type LigneDuDossier,
  type MotifEcart,
  type ResultatDetail,
  type ResultatDocument,
  type TypePiece,
} from "../../dossiers/ConsultationDossier";
import { estCauseEchec, estStatutDossier } from "../../dossiers/ConsultationDossiers";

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
const TYPES_PIECE: readonly TypePiece[] = ["JPEG", "PNG", "PDF"];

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

function estObjet(valeur: unknown): valeur is Record<string, unknown> {
  return typeof valeur === "object" && valeur !== null && !Array.isArray(valeur);
}

function aLeCode(contenu: unknown, code: string): boolean {
  if (!estObjet(contenu) || !Array.isArray(contenu.erreurs)) return false;
  return (contenu.erreurs as unknown[]).some((erreur) => estObjet(erreur) && erreur.code === code);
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
  const valide = statut === "VALIDE";
  // Une cause si et seulement si échec, ou validé sans comparaison (contrôle manuel, #12) ;
  // une comparaison seulement pour une lecture terminée, validée ou non.
  const sansLecture = statut === "OCR_ECHEC" || (valide && !comparee);
  const cause = sansLecture && estCauseEchec(causeEchec) ? causeEchec : null;
  if (sansLecture ? cause === null : causeEchec !== null) return undefined;
  if (comparee && statut !== "OCR_TERMINE" && !valide) return undefined;
  // Absente d'un contrat antérieur à #135 : nulle hors validation.
  const valideLe = contenu.valideLe ?? null;
  if (valide ? !estInstant(valideLe) : valideLe !== null) return undefined;
  const champs = lignesDuContrat(contenu.champs, comparee, valide);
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
    valideLe: valideLe as string | null,
    champs,
  };
}

/** Instant ISO 8601 en UTC ou avec décalage, comme le sérialise le backend. */
function estInstant(valeur: unknown): valeur is string {
  return (
    typeof valeur === "string" &&
    /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}(:\d{2}(\.\d+)?)?(Z|[+-]\d{2}:\d{2})$/.test(valeur)
  );
}

/** Les 6 lignes, dans l'ordre du formulaire, cohérentes avec `comparee`. */
function lignesDuContrat(
  champs: unknown,
  comparee: boolean,
  valide: boolean,
): LigneDuDossier[] | undefined {
  if (!Array.isArray(champs) || champs.length !== CHAMPS_DU_DOSSIER.length) return undefined;
  const lignes: LigneDuDossier[] = [];
  for (const [rang, element] of (champs as unknown[]).entries()) {
    const ligne = ligneDuContrat(element, comparee, valide);
    if (ligne === undefined || ligne.champ !== CHAMPS_DU_DOSSIER[rang]) return undefined;
    lignes.push(ligne);
  }
  return lignes;
}

function ligneDuContrat(
  element: unknown,
  comparee: boolean,
  valide: boolean,
): LigneDuDossier | undefined {
  if (!estObjet(element)) return undefined;
  const { champ, valeurSaisie, valeurLue, verdict, motif } = element;
  if (typeof valeurSaisie !== "string") return undefined;
  if (valeurLue !== null && typeof valeurLue !== "string") return undefined;
  const retenue = valeurRetenueDuContrat(element, valide, valeurLue !== null);
  if (retenue === undefined) return undefined;
  const ligne = {
    champ: champ as LigneDuDossier["champ"],
    valeurSaisie,
    valeurLue,
    ...retenue,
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

type ValeurRetenue = Pick<LigneDuDossier, "valeurRetenue" | "origine">;

/**
 * Valeur retenue et origine : présentes si et seulement si le dossier est validé (#135) ; une
 * lecture ne peut être retenue que si une valeur a été lue. Absentes d'un contrat antérieur.
 */
function valeurRetenueDuContrat(
  element: Record<string, unknown>,
  valide: boolean,
  lue: boolean,
): ValeurRetenue | undefined {
  const valeurRetenue = element.valeurRetenue ?? null;
  const origine = element.origine ?? null;
  if (!valide) {
    return valeurRetenue === null && origine === null
      ? { valeurRetenue: null, origine: null }
      : undefined;
  }
  if (typeof valeurRetenue !== "string" || valeurRetenue === "") return undefined;
  if (!ORIGINES_VALEUR.includes(origine as OrigineValeur)) return undefined;
  if (origine === "LECTURE" && !lue) return undefined;
  return { valeurRetenue, origine: origine as OrigineValeur };
}

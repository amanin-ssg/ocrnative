import {
  CHAMPS_DU_DOSSIER,
  MOTIFS_ECART,
  ORIGINES_VALEUR,
  type DetailDossier,
  type LigneDuDossier,
  type MotifEcart,
  type OrigineValeur,
  type TypePiece,
} from "../../dossiers/ConsultationDossier";
import { estCauseEchec, estStatutDossier } from "../../dossiers/ConsultationDossiers";

/**
 * Lecture stricte du détail d'un dossier (docs/contrat-detail-dossier.json), partagée par la
 * consultation et par la réponse de la validation (#135) : hors contrat, `undefined`.
 */

const TYPES_PIECE: readonly TypePiece[] = ["JPEG", "PNG", "PDF"];

export function estObjet(valeur: unknown): valeur is Record<string, unknown> {
  return typeof valeur === "object" && valeur !== null && !Array.isArray(valeur);
}

export function aLeCode(contenu: unknown, code: string): boolean {
  if (!estObjet(contenu) || !Array.isArray(contenu.erreurs)) return false;
  return (contenu.erreurs as unknown[]).some((erreur) => estObjet(erreur) && erreur.code === code);
}

/** Détail du contrat, ou `undefined` si le corps n'est pas ce contrat ou est incohérent. */
export function detailDuContrat(contenu: unknown): DetailDossier | undefined {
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

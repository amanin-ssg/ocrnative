import type {
  ChampDuDossier,
  DetailDossier,
  LigneDuDossier,
  MotifEcart,
  OrigineValeur,
  TypePiece,
} from "../../shared/dossiers/ConsultationDossier";
import { CHAMPS_COMPARES } from "../liste/libelles";

export const LIBELLES_CHAMP: Record<ChampDuDossier, string> = {
  nomDeNaissance: "Nom de naissance",
  prenoms: "Prénoms",
  dateDeNaissance: "Date de naissance",
  lieuDeNaissance: "Lieu de naissance",
  numeroDocument: "Numéro du document",
  dateExpiration: "Date d'expiration",
};

export const LIBELLES_MOTIF: Record<MotifEcart, string> = {
  VALEURS_DIFFERENTES: "valeurs différentes",
  NON_LU_ABSENT: "absent de la carte",
  NON_LU_ILLISIBLE: "illisible sur la carte",
  DATE_NON_INTERPRETABLE: "date lue non interprétable",
};

/** « 0 champ en erreur sur 6 », « 1 champ… », « 3 champs… » (précision du BO P3, 22/12). */
export function syntheseDesEcarts(nombre: number): string {
  const champ = nombre > 1 ? "champs" : "champ";
  return `${String(nombre)} ${champ} en erreur sur ${String(CHAMPS_COMPARES)}`;
}

/** Nature de la pièce : le backend sert toujours une image, un PDF y est rendu. */
const NATURES_DU_TYPE: Record<TypePiece, string> = {
  JPEG: "Image JPG",
  PNG: "Image PNG",
  PDF: "PDF rendu en image",
};

/**
 * Mention sous le document : « – recto » seulement pour une carte reconnue (remarque du BO
 * de #11, reprise en #136), comme l'alternative ci-dessous.
 */
export function mentionDuType({ typePiece, causeEchec }: DetailDossier): string {
  const nature = NATURES_DU_TYPE[typePiece];
  return causeEchec === "DOCUMENT_NON_RECONNU" ? nature : `${nature} – recto`;
}

/**
 * Alternative du document : sa nature, pas son contenu, que porte le tableau. Un document non
 * reconnu n'est pas forcément un recto de carte (précision du BO P1, 22/12).
 */
export function alternativeDuDocument({ numero, causeEchec }: DetailDossier): string {
  return causeEchec === "DOCUMENT_NON_RECONNU"
    ? `Document déposé pour le dossier ${numero}`
    : `Recto de la carte d'identité déposée pour le dossier ${numero}`;
}

/** Origine d'une valeur retenue, telle que l'agent la lit (maquettes 25 et 28). */
export function libelleDOrigine(ligne: LigneDuDossier, origine: OrigineValeur): string {
  switch (origine) {
    case "SAISIE":
      return ligne.verdict === "CONFORME" ? "Saisie (conforme)" : "Saisie de l'usager";
    case "LECTURE":
      return "Lecture de la carte";
    case "CORRECTION":
      return "Correction de l'agent";
  }
}

/** Instant ISO → « 22/12/2026 », à l'heure de Paris (le service est français). */
export function formaterDateDeValidation(instant: string): string {
  return new Intl.DateTimeFormat("fr-FR", {
    timeZone: "Europe/Paris",
    day: "2-digit",
    month: "2-digit",
    year: "numeric",
  }).format(new Date(instant));
}

/** « 1 correction, 1 valeur lue retenue. » ; rien quand toutes les saisies sont gardées. */
export function resumeDeValidation({ champs }: DetailDossier): string {
  const corrections = champs.filter((l) => l.origine === "CORRECTION").length;
  const lues = champs.filter((l) => l.origine === "LECTURE").length;
  const parties = [
    corrections > 0 ? `${String(corrections)} correction${corrections > 1 ? "s" : ""}` : "",
    lues > 0 ? `${String(lues)} valeur${lues > 1 ? "s lues retenues" : " lue retenue"}` : "",
  ].filter((partie) => partie !== "");
  return parties.length === 0 ? "" : `${parties.join(", ")}.`;
}

import type {
  ChampDuDossier,
  DetailDossier,
  MotifEcart,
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

/** Mention sous le recto : le backend sert toujours une image, un PDF y est rendu. */
export const MENTIONS_DU_TYPE: Record<TypePiece, string> = {
  JPEG: "Image JPG – recto",
  PNG: "Image PNG – recto",
  PDF: "PDF rendu en image – recto",
};

/**
 * Alternative du document : sa nature, pas son contenu, que porte le tableau. Un document non
 * reconnu n'est pas forcément un recto de carte (précision du BO P1, 22/12).
 */
export function alternativeDuDocument({ numero, statut, causeEchec }: DetailDossier): string {
  return statut === "OCR_ECHEC" && causeEchec === "DOCUMENT_NON_RECONNU"
    ? `Document déposé pour le dossier ${numero}`
    : `Recto de la carte d'identité déposée pour le dossier ${numero}`;
}

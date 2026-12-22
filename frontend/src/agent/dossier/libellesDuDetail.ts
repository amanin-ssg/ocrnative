import type { ChampDuDossier, MotifEcart } from "../../shared/dossiers/ConsultationDossier";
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

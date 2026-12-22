import type {
  ChampDuDossier,
  DetailDossier,
  LigneDuDossier,
  OrigineValeur,
} from "../../../shared/dossiers/ConsultationDossier";
import type {
  ChampRetenu,
  DemandeDeValidation,
  ErreurDeValidation,
} from "../../../shared/dossiers/ValidationDossier";
import { CHAMPS_DU_DOSSIER } from "../../../shared/dossiers/ConsultationDossier";
import type { DateCalendaire } from "../../../shared/horloge/Horloge";
import {
  LIBELLES,
  type DateSaisie,
  type SaisieIdentite,
} from "../../../shared/identite/saisieIdentite";
import type { CodeErreur } from "../../../shared/identite/validation/codes";
import { aUnMessage, messageErreur } from "../../../shared/identite/validation/messages";
import { validerSaisie } from "../../../shared/identite/validation/validerSaisie";

/**
 * Décision de l'agent (US-12.4) : pour chaque champ à trancher, la valeur retenue (saisie,
 * lecture ou correction). Modèle pur, sans React, rejoué par la table unique des règles.
 */

export type ChampDate = "dateDeNaissance" | "dateExpiration";

export const estChampDate = (champ: ChampDuDossier): champ is ChampDate =>
  champ === "dateDeNaissance" || champ === "dateExpiration";

/** Correction tapée par l'agent : un texte, ou trois parties pour une date. */
export type Correction = string | DateSaisie;

export type Decision = {
  choix: Partial<Record<ChampDuDossier, OrigineValeur>>;
  corrections: Partial<Record<ChampDuDossier, Correction>>;
  /** Case « J'ai contrôlé ces informations… », exigée en contrôle manuel. */
  controleAtteste: boolean;
};

/** Champ de la case de contrôle manuel, nommé comme dans le contrat de #135. */
export const CONTROLE_MANUEL = "controleManuelAtteste";

export type CibleDErreur = ChampDuDossier | typeof CONTROLE_MANUEL;

export type CodeDecision =
  | CodeErreur
  | "CHOIX_OBLIGATOIRE"
  | "LECTURE_INDISPONIBLE"
  | "CONTROLE_MANUEL_OBLIGATOIRE"
  // Lecture ou correction envoyée pour un champ conforme (#144) : seul le backend la refuse.
  | "CHOIX_INATTENDU";

/** Au plus une erreur par champ, plus celle de la case de contrôle manuel. */
export type ErreursDecision = Partial<Record<CibleDErreur, CodeDecision>>;

/** Écarts d'une lecture comparée, ou contrôle manuel des 6 champs après un échec. */
export type ModeDeDecision = "ecarts" | "controleManuel";

export function modeDeDecision(dossier: DetailDossier): ModeDeDecision | undefined {
  if (dossier.statut === "OCR_TERMINE" && dossier.comparee) return "ecarts";
  if (dossier.statut === "OCR_ECHEC") return "controleManuel";
  return undefined;
}

/** Champs proposés, dans l'ordre du formulaire : les conformes gardent la saisie. */
export function champsADecider(dossier: DetailDossier): ChampDuDossier[] {
  const mode = modeDeDecision(dossier);
  if (mode === undefined) return [];
  return dossier.champs
    .filter((ligne) => mode === "controleManuel" || ligne.verdict === "EN_ERREUR")
    .map((ligne) => ligne.champ);
}

/** Aucun choix par défaut sur un écart ; la saisie est préchoisie en contrôle manuel. */
export function decisionInitiale(dossier: DetailDossier): Decision {
  const choix: Decision["choix"] = {};
  if (modeDeDecision(dossier) === "controleManuel") {
    for (const champ of champsADecider(dossier)) choix[champ] = "SAISIE";
  }
  return { choix, corrections: {}, controleAtteste: false };
}

/**
 * Contrôle local de toute la décision, avant la confirmation : choix de chaque champ tranché,
 * puis les 6 valeurs retenues revalidées comme le fait le backend, quelle que soit leur origine,
 * à la date de dépôt (E1) et ensemble (E2). Un champ conforme peut donc recevoir une erreur.
 */
export function validerDecision(dossier: DetailDossier, decision: Decision): ErreursDecision {
  const erreurs: ErreursDecision = {};
  const aDecider = new Set(champsADecider(dossier));
  const regles = validerSaisie(valeursRetenues(dossier, decision), dateDeDepot(dossier));
  for (const champ of CHAMPS_DU_DOSSIER) {
    const code =
      (aDecider.has(champ) ? erreurDeChoix(dossier, decision, champ) : undefined) ?? regles[champ];
    if (code !== undefined) erreurs[champ] = code;
  }
  if (modeDeDecision(dossier) === "controleManuel" && !decision.controleAtteste) {
    erreurs[CONTROLE_MANUEL] = "CONTROLE_MANUEL_OBLIGATOIRE";
  }
  return erreurs;
}

/** Contrôle d'une seule cible, pour retirer son erreur dès qu'elle est corrigée. */
export function validerCible(
  dossier: DetailDossier,
  decision: Decision,
  cible: CibleDErreur,
): CodeDecision | undefined {
  return validerDecision(dossier, decision)[cible];
}

function erreurDeChoix(
  dossier: DetailDossier,
  decision: Decision,
  champ: ChampDuDossier,
): CodeDecision | undefined {
  const choix = decision.choix[champ];
  if (choix === undefined) return "CHOIX_OBLIGATOIRE";
  if (choix === "LECTURE" && ligneDu(dossier, champ).valeurLue === null) {
    return "LECTURE_INDISPONIBLE";
  }
  return undefined;
}

function ligneDu(dossier: DetailDossier, champ: ChampDuDossier) {
  const ligne = dossier.champs.find((l) => l.champ === champ);
  if (ligne === undefined) throw new Error(`Champ ${champ} absent du dossier`);
  return ligne;
}

/** « 2026-12-18 » → date du calendrier. */
function dateDeDepot({ deposeLe }: DetailDossier): DateCalendaire {
  const [annee = 0, mois = 0, jour = 0] = deposeLe.split("-").map(Number);
  return { annee, mois, jour };
}

/**
 * Expiration conforme mais dépassée au dépôt (arbitrage BO de #144) : la carte et la saisie
 * concordent sur une carte expirée, le dossier n'est pas validable. Aucune correction proposée.
 */
export function correctionFermee(dossier: DetailDossier, champ: ChampDuDossier): boolean {
  if (champ !== "dateExpiration" || modeDeDecision(dossier) !== "ecarts") return false;
  const ligne = ligneDu(dossier, champ);
  if (ligne.verdict !== "CONFORME") return false;
  const { jour, mois, annee } = enDateSaisie(ligne.valeurSaisie);
  const depot = dateDeDepot(dossier);
  const expiration = Number(annee) * 10_000 + Number(mois) * 100 + Number(jour);
  return expiration < depot.annee * 10_000 + depot.mois * 100 + depot.jour;
}

/** « 14/07/1990 » ou « 14 07 1990 » → trois parties. */
function enDateSaisie(texte: string): DateSaisie {
  const [jour = "", mois = "", annee = ""] = texte.trim().split(/[\s/.-]+/);
  return { jour, mois, annee };
}

/** Identité faite des valeurs retenues (la saisie pour un champ conforme ou non tranché). */
function valeursRetenues(dossier: DetailDossier, decision: Decision): SaisieIdentite {
  const texte = (champ: ChampDuDossier): string => {
    const ligne = ligneDu(dossier, champ);
    const choix = decision.choix[champ];
    if (choix === "CORRECTION") {
      const correction = decision.corrections[champ] ?? "";
      return typeof correction === "string" ? correction : "";
    }
    if (choix === "LECTURE") return ligne.valeurLue ?? "";
    return ligne.valeurSaisie;
  };
  const date = (champ: ChampDate): DateSaisie => {
    if (decision.choix[champ] === "CORRECTION") {
      const correction = decision.corrections[champ];
      return typeof correction === "object" ? correction : { jour: "", mois: "", annee: "" };
    }
    return enDateSaisie(texte(champ));
  };
  return {
    nomDeNaissance: texte("nomDeNaissance"),
    nomDUsage: "",
    prenoms: texte("prenoms"),
    dateDeNaissance: date("dateDeNaissance"),
    lieuDeNaissance: texte("lieuDeNaissance"),
    numeroDocument: texte("numeroDocument"),
    dateExpiration: date("dateExpiration"),
  };
}

/** « Saisissez … » à la troisième personne : l'agent corrige l'identité d'un autre. */
const OBLIGATOIRE: Record<ChampDuDossier, string> = {
  nomDeNaissance: "Saisissez le nom de naissance",
  prenoms: "Saisissez les prénoms",
  dateDeNaissance: "Saisissez la date de naissance",
  lieuDeNaissance: "Saisissez le lieu de naissance",
  numeroDocument: "Saisissez le numéro du document",
  dateExpiration: "Saisissez la date d'expiration",
};

/**
 * Message sous le groupe et dans le récapitulatif. Les règles de la saisie gardent le message de
 * la saisie de l'usager, sauf ceux qui s'adressent à l'usager (« votre ») ou au jour présent.
 */
export function messageDeDecision(cible: CibleDErreur, code: CodeDecision): string {
  if (cible === CONTROLE_MANUEL) {
    return "Cochez la case pour confirmer que vous avez contrôlé ces informations sur le document déposé";
  }
  const libelle = LIBELLES[cible];
  switch (code) {
    case "CHOIX_OBLIGATOIRE":
      return `Choisissez la valeur à retenir pour « ${libelle} »`;
    case "LECTURE_INDISPONIBLE":
      return `Rien n'a été lu sur la carte pour « ${libelle} » : choisissez une autre valeur`;
    case "CONTROLE_MANUEL_OBLIGATOIRE":
      return messageDeDecision(CONTROLE_MANUEL, code);
    case "CHOIX_INATTENDU":
      return `« ${libelle} » est conforme à la carte : retenez la saisie de l'usager`;
    case "OBLIGATOIRE":
      return OBLIGATOIRE[cible];
    case "DOCUMENT_EXPIRE":
      return "La carte était expirée au dépôt : la date d'expiration doit être celle du dépôt ou plus tard";
    default:
      return messageErreur(cible, code);
  }
}

/** Libellé d'une cible dans le récapitulatif. */
export function libelleDeCible(cible: CibleDErreur): string {
  return cible === CONTROLE_MANUEL ? "Contrôle manuel" : LIBELLES[cible];
}

/** Ordre du récapitulatif : celui du formulaire, puis la case. */
export const CIBLES_DANS_L_ORDRE: readonly CibleDErreur[] = [...CHAMPS_DU_DOSSIER, CONTROLE_MANUEL];

/** Corps de la validation (#135) : chaque champ tranché ; la correction seulement si corrigé. */
export function demandeDeValidation(
  dossier: DetailDossier,
  decision: Decision,
): DemandeDeValidation {
  return {
    champs: dossier.champs.flatMap(({ champ }): ChampRetenu[] => {
      const retenue = decision.choix[champ];
      if (retenue === undefined) return [];
      const correction = decision.corrections[champ];
      return retenue === "CORRECTION"
        ? [{ champ, retenue, correction: correction ?? "" }]
        : [{ champ, retenue }];
    }),
    controleManuelAtteste: decision.controleAtteste,
  };
}

export type ValeurRetenueAffichee = {
  ligne: LigneDuDossier;
  valeur: string;
  origine: OrigineValeur;
};

/** Valeur que la validation retiendra pour chacun des 6 champs, pour la confirmation. */
export function valeursAConfirmer(
  dossier: DetailDossier,
  decision: Decision,
): ValeurRetenueAffichee[] {
  return dossier.champs.map((ligne) => {
    const origine = decision.choix[ligne.champ] ?? "SAISIE";
    const correction = decision.corrections[ligne.champ] ?? "";
    const valeur =
      origine === "LECTURE"
        ? (ligne.valeurLue ?? "")
        : origine === "SAISIE"
          ? ligne.valeurSaisie
          : typeof correction === "string"
            ? correction.trim()
            : [correction.jour.padStart(2, "0"), correction.mois.padStart(2, "0"), correction.annee]
                .map((partie) => partie.trim())
                .join("/");
    return { ligne, valeur, origine };
  });
}

/** Codes propres à la décision, portés par le choix et non par une valeur corrigée. */
const CODES_DE_DECISION: readonly string[] = Object.keys({
  CHOIX_OBLIGATOIRE: true,
  LECTURE_INDISPONIBLE: true,
  CONTROLE_MANUEL_OBLIGATOIRE: true,
  CHOIX_INATTENDU: true,
} satisfies Record<Exclude<CodeDecision, CodeErreur>, true>);

/** Erreur d'une règle de saisie, portée par la valeur corrigée plutôt que par le choix. */
export const estErreurDeSaisie = (code: CodeDecision): code is CodeErreur =>
  !CODES_DE_DECISION.includes(code);

/**
 * Erreurs d'un 400 du backend, sur les champs du formulaire ; `undefined` si l'une d'elles est
 * inconnue du front (champ ou code) : l'agent ne saurait pas quoi corriger, c'est une panne.
 */
export function erreursDuBackend(
  erreurs: readonly ErreurDeValidation[],
): ErreursDecision | undefined {
  const traduites: ErreursDecision = {};
  for (const { champ, code } of erreurs) {
    if (champ === CONTROLE_MANUEL) {
      if (code !== "CONTROLE_MANUEL_OBLIGATOIRE") return undefined;
      traduites[CONTROLE_MANUEL] = code;
      continue;
    }
    if (!(CHAMPS_DU_DOSSIER as readonly string[]).includes(champ)) return undefined;
    const cible = champ as ChampDuDossier;
    if (CODES_DE_DECISION.includes(code)) traduites[cible] ??= code as CodeDecision;
    else if (aUnMessage(cible, code)) traduites[cible] ??= code;
    else return undefined;
  }
  return traduites;
}

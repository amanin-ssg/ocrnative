import type { DateCalendaire } from "../../../shared/horloge/Horloge";
import type { DateSaisie } from "../saisieIdentite";
import type { CodeErreur } from "./codes";
import { normaliserTexte } from "./validationTexte";

type Partie = keyof DateSaisie;
const PARTIES: readonly Partie[] = ["jour", "mois", "annee"];
const FORMAT: Record<Partie, RegExp> = {
  jour: /^[0-9]{1,2}$/,
  mois: /^[0-9]{1,2}$/,
  annee: /^[0-9]{4}$/,
};
const AGE_MAXIMAL = 120;
/** Durée de validité maximale d'une carte d'identité (#48). */
const VALIDITE_MAXIMALE = 10;

/**
 * Chaque partie normalisée comme un texte (espaces réduits et rognés), comme le domaine : un
 * espace intérieur (« 1 4 ») reste et rend la date mal formée.
 */
function normaliser(date: DateSaisie): DateSaisie {
  return {
    jour: normaliserTexte(date.jour),
    mois: normaliserTexte(date.mois),
    annee: normaliserTexte(date.annee),
  };
}

function joursDansLeMois(annee: number, mois: number): number {
  return new Date(Date.UTC(annee, mois, 0)).getUTCDate();
}

/** Comparaison de deux dates du calendrier : négatif, nul ou positif. */
function comparer(a: DateCalendaire, b: DateCalendaire): number {
  return a.annee - b.annee || a.mois - b.mois || a.jour - b.jour;
}

type Lecture = { date: DateCalendaire } | { code: CodeErreur };

/** Règles communes aux deux dates : présence, format, existence (bissextiles comprises). */
function lire(saisie: DateSaisie): Lecture {
  const d = normaliser(saisie);
  if (PARTIES.some((p) => d[p] === "")) return { code: "OBLIGATOIRE" };
  if (PARTIES.some((p) => !FORMAT[p].test(d[p]))) return { code: "DATE_MAL_FORMEE" };
  const date = { annee: Number(d.annee), mois: Number(d.mois), jour: Number(d.jour) };
  const existe =
    date.mois >= 1 &&
    date.mois <= 12 &&
    date.jour >= 1 &&
    date.jour <= joursDansLeMois(date.annee, date.mois);
  return existe ? { date } : { code: "DATE_INEXISTANTE" };
}

/** Naissance strictement passée, et âge de 120 ans au plus (le jour anniversaire compris). */
export function validerDateNaissance(
  saisie: DateSaisie,
  aujourdhui: DateCalendaire,
): CodeErreur | undefined {
  const lecture = lire(saisie);
  if ("code" in lecture) return lecture.code;
  if (comparer(lecture.date, aujourdhui) >= 0) return "DATE_NAISSANCE_FUTURE";
  const limite = { ...aujourdhui, annee: aujourdhui.annee - AGE_MAXIMAL };
  if (comparer(lecture.date, limite) < 0) return "AGE_MAXIMAL_DEPASSE";
  return undefined;
}

/**
 * Expiration aujourd'hui ou plus tard, au plus dans 10 ans (le jour anniversaire compris), puis
 * postérieure à la naissance quand celle-ci est une
 * date existante (même future : son erreur est signalée sur son propre groupe). La naissance est
 * relue ici à dessein, comme `dateExistante` côté domaine.
 */
export function validerDateExpiration(
  saisie: DateSaisie,
  naissance: DateSaisie,
  aujourdhui: DateCalendaire,
): CodeErreur | undefined {
  const lecture = lire(saisie);
  if ("code" in lecture) return lecture.code;
  if (comparer(lecture.date, aujourdhui) < 0) return "DOCUMENT_EXPIRE";
  const limite = { ...aujourdhui, annee: aujourdhui.annee + VALIDITE_MAXIMALE };
  if (comparer(lecture.date, limite) > 0) return "EXPIRATION_TROP_LOINTAINE";
  const dateDeNaissance = lire(naissance);
  if ("date" in dateDeNaissance && comparer(lecture.date, dateDeNaissance.date) <= 0) {
    return "EXPIRATION_AVANT_NAISSANCE";
  }
  return undefined;
}

/**
 * Champs du groupe à marquer invalides : ceux qui manquent ou sont mal formés, sinon les trois
 * (l'erreur porte sur la date entière). Le premier est la cible du lien du récapitulatif.
 */
export function partiesEnErreur(saisie: DateSaisie, code: CodeErreur): Partie[] {
  const d = normaliser(saisie);
  if (code === "OBLIGATOIRE") return PARTIES.filter((p) => d[p] === "");
  if (code === "DATE_MAL_FORMEE") return PARTIES.filter((p) => !FORMAT[p].test(d[p]));
  return [...PARTIES];
}

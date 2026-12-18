import type { DateCalendaire } from "../../../shared/horloge/Horloge";
import type { DateSaisie } from "../saisieIdentite";
import type { CodeErreur } from "./codes";

export function validerDateNaissance(_d: DateSaisie, _a: DateCalendaire): CodeErreur | undefined {
  throw new Error("à écrire");
}

export function validerDateExpiration(
  _d: DateSaisie,
  _n: DateSaisie,
  _a: DateCalendaire,
): CodeErreur | undefined {
  throw new Error("à écrire");
}

export function partiesEnErreur(_d: DateSaisie, _c: CodeErreur): (keyof DateSaisie)[] {
  throw new Error("à écrire");
}

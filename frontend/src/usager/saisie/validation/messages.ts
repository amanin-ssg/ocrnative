import type { ChampDate, ChampTexte } from "../saisieIdentite";
import type { CodeErreur } from "./codes";

export function messageErreur(_champ: ChampTexte | ChampDate, _code: CodeErreur): string {
  throw new Error("à écrire");
}

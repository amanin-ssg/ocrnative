import { AlerteErreurs } from "../../shared/formulaire/AlerteErreurs";
import { LIBELLES, type SaisieIdentite } from "../../shared/identite/saisieIdentite";
import type { CodeErreur } from "../../shared/identite/validation/codes";
import { messageErreur } from "../../shared/identite/validation/messages";
import { partiesEnErreur } from "../../shared/identite/validation/validationDate";
import {
  CHAMPS_DANS_L_ORDRE,
  type Champ,
  type ErreursSaisie,
} from "../../shared/identite/validation/validerSaisie";

/** Champ à atteindre depuis le lien : le champ texte, ou la première partie fautive d'une date. */
function cible(champ: Champ, code: CodeErreur, saisie: SaisieIdentite): string {
  if (champ === "dateDeNaissance" || champ === "dateExpiration") {
    const [premiere = "jour"] = partiesEnErreur(saisie[champ], code);
    return `${champ}-${premiere}`;
  }
  return champ;
}

type RecapitulatifErreursProps = {
  /** Erreurs et saisie de la dernière soumission : le récapitulatif ne change qu'à la suivante. */
  erreurs: ErreursSaisie;
  saisie: SaisieIdentite;
  soumission: number;
};

/**
 * Récapitulatif des erreurs de l'étape 1 : liens au texte « <libellé> : <message affiché sous
 * le champ> », vers le champ texte ou la première partie fautive d'une date.
 */
export function RecapitulatifErreurs({ erreurs, saisie, soumission }: RecapitulatifErreursProps) {
  const liens = CHAMPS_DANS_L_ORDRE.flatMap((champ) => {
    const code = erreurs[champ];
    return code === undefined
      ? []
      : [
          {
            cible: cible(champ, code, saisie),
            texte: `${LIBELLES[champ]} : ${messageErreur(champ, code)}`,
          },
        ];
  });
  return <AlerteErreurs liens={liens} soumission={soumission} />;
}

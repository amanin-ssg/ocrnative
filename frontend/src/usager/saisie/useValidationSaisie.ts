import { useEffect, useState } from "react";
import { useHorloge } from "../../shared/horloge/useHorloge";
import { useParcoursUsager } from "../parcours/useParcoursUsager";
import type { SaisieIdentite } from "../../shared/identite/saisieIdentite";
import {
  CHAMPS_DANS_L_ORDRE,
  type Champ,
  type ErreursSaisie,
  validerChamp,
  validerSaisie,
} from "../../shared/identite/validation/validerSaisie";

/** Dernière soumission en erreur : ses erreurs, la saisie d'alors et son numéro. */
export type Soumission = { erreurs: ErreursSaisie; saisie: SaisieIdentite; numero: number };

/**
 * Saisie de l'identité et ses erreurs. Rien n'est validé avant la première soumission ; ensuite,
 * les champs signalés à la dernière soumission sont revalidés à chaque modification, pour que
 * l'erreur disparaisse dès que le champ est corrigé, sans en signaler de nouvelles à la frappe.
 */
export function useValidationSaisie() {
  // Gardée par le parcours, pour revenir de l'étape 2 sans ressaisie (US-5.6).
  const { saisie, modifierSaisie, erreursRenvoyees, renvoyerErreurs } = useParcoursUsager();
  // Erreurs refusées par le serveur à l'envoi (US-6.5) : affichées comme une soumission.
  const [erreurs, setErreurs] = useState<ErreursSaisie>(erreursRenvoyees ?? {});
  const [champsSignales, setChampsSignales] = useState<readonly Champ[]>(() =>
    CHAMPS_DANS_L_ORDRE.filter((champ) => erreursRenvoyees?.[champ] !== undefined),
  );
  // Instantané de la dernière soumission en erreur, pour le récapitulatif (US-5.4).
  const [soumission, setSoumission] = useState<Soumission | undefined>(() =>
    erreursRenvoyees === undefined ? undefined : { erreurs: erreursRenvoyees, saisie, numero: 1 },
  );
  // Affichées une fois : un retour ultérieur à l'étape 1 repart sans elles.
  useEffect(() => {
    if (erreursRenvoyees !== undefined) renvoyerErreurs(undefined);
  }, [erreursRenvoyees, renvoyerErreurs]);
  const horloge = useHorloge();

  const modifier = (nouvelle: SaisieIdentite) => {
    const aujourdhui = horloge.aujourdhui();
    const revalidees: ErreursSaisie = {};
    for (const champ of champsSignales) {
      const code = validerChamp(nouvelle, champ, aujourdhui);
      if (code !== undefined) revalidees[champ] = code;
    }
    modifierSaisie(nouvelle);
    setErreurs(revalidees);
  };

  /** Valide toute la saisie, affiche et renvoie ses erreurs (vides si elle est conforme). */
  const soumettre = (): ErreursSaisie => {
    const trouvees = validerSaisie(saisie, horloge.aujourdhui());
    setErreurs(trouvees);
    const signales = CHAMPS_DANS_L_ORDRE.filter((champ) => trouvees[champ] !== undefined);
    setChampsSignales(signales);
    setSoumission(
      signales.length === 0
        ? undefined
        : { erreurs: trouvees, saisie, numero: (soumission?.numero ?? 0) + 1 },
    );
    return trouvees;
  };

  return { saisie, erreurs, soumission, modifier, soumettre };
}

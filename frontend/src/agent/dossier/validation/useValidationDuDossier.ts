import { useState } from "react";
import type { DetailDossier } from "../../../shared/dossiers/ConsultationDossier";
import { demandeDeValidation, erreursDuBackend, type Decision } from "../decision/decision";
import { ID_VALIDER, type ErreursDuServeur } from "../decision/DecisionDeLAgent";
import type { IssueAffichee } from "./AlerteDeValidation";
import { useValiderDossier } from "./useValiderDossier";

/**
 * Déroulé de la validation (US-12.5) : confirmation, envoi, puis issue. La décision reste
 * affichée et intacte tant que le dossier n'est pas validé (panne, 400).
 */
export function useValidationDuDossier(dossier: DetailDossier) {
  const envoi = useValiderDossier(dossier.numero);
  const [aConfirmer, setAConfirmer] = useState<Decision>();
  const [alerte, setAlerte] = useState<{ issue: IssueAffichee; envoi: number }>();
  const [erreursDuServeur, setErreursDuServeur] = useState<ErreursDuServeur>();
  const [envois, setEnvois] = useState(0);

  const afficher = (issue: IssueAffichee, numero: number) => {
    setAlerte({ issue, envoi: numero });
  };

  const confirmer = () => {
    if (aConfirmer === undefined) return;
    const numero = envois + 1;
    setEnvois(numero);
    envoi.mutate(demandeDeValidation(dossier, aConfirmer), {
      onSuccess: (resultat) => {
        setAConfirmer(undefined);
        switch (resultat.issue) {
          case "valide":
          case "dejaValide":
          case "nonValidable":
            afficher(resultat.issue, numero);
            return;
          case "refusee": {
            const erreurs = erreursDuBackend(resultat.erreurs);
            if (erreurs === undefined) {
              afficher("panne", numero);
              return;
            }
            setAlerte(undefined);
            setErreursDuServeur({ soumission: numero, erreurs });
            return;
          }
          case "inconnu":
            // Le détail relu mène à « Dossier introuvable ».
            setAlerte(undefined);
            return;
          case "panne":
            afficher("panne", numero);
        }
      },
    });
  };

  return {
    aConfirmer,
    alerte,
    erreursDuServeur,
    enCours: envoi.isPending,
    demanderConfirmation: (decision: Decision) => {
      setAConfirmer(decision);
    },
    confirmer,
    /** La fenêtre est déjà fermée : le focus revient sur « Valider le dossier… ». */
    revenir: () => {
      setAConfirmer(undefined);
      document.getElementById(ID_VALIDER)?.focus();
    },
  };
}

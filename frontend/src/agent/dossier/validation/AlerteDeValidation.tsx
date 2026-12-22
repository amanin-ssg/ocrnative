import { useEffect, useRef } from "react";
import type { DetailDossier } from "../../../shared/dossiers/ConsultationDossier";
import { formaterDateDeValidation, resumeDeValidation } from "../libellesDuDetail";

export type IssueAffichee = "valide" | "dejaValide" | "nonValidable" | "panne";

/**
 * Issue de la validation (US-12.5), focalisée à chaque envoi : succès, conflit (409) ou panne.
 * Le numéro d'envoi replace le focus même quand la même issue se répète.
 */
export function AlerteDeValidation({
  issue,
  envoi,
  dossier,
}: {
  issue: IssueAffichee;
  envoi: number;
  dossier: DetailDossier;
}) {
  const alerte = useRef<HTMLDivElement>(null);
  useEffect(() => {
    alerte.current?.focus();
  }, [envoi]);

  const { titre, texte, type, role } = contenu(issue, dossier);
  return (
    <div ref={alerte} tabIndex={-1} role={role} className={`fr-alert fr-alert--${type} fr-mb-3w`}>
      <h2 className="fr-alert__title">{titre}</h2>
      <p>{texte}</p>
    </div>
  );
}

function contenu(issue: IssueAffichee, dossier: DetailDossier) {
  switch (issue) {
    case "valide": {
      const resume = resumeDeValidation(dossier);
      return {
        titre: `Dossier validé le ${dossier.valideLe === null ? "" : formaterDateDeValidation(dossier.valideLe)}`,
        texte: `${resume === "" ? "" : `${resume} `}Le dossier est désormais en lecture seule.`,
        type: "success",
        role: "status",
      } as const;
    }
    case "dejaValide":
      return {
        titre: "Ce dossier a déjà été validé",
        texte: "Les valeurs retenues lors de cette validation sont affichées ci-dessous.",
        type: "info",
        role: "status",
      } as const;
    case "nonValidable":
      return {
        titre: "Ce dossier ne peut pas être validé",
        texte: "Son statut a changé entre-temps : le détail a été rechargé.",
        type: "warning",
        role: "alert",
      } as const;
    case "panne":
      return {
        titre: "La validation n'a pas pu être enregistrée.",
        texte: "Votre décision est conservée : réessayez.",
        type: "error",
        role: "alert",
      } as const;
  }
}

import type { ReactNode } from "react";
import type { ConsultationDossier } from "./ConsultationDossier";
import { ConsultationDossierContext } from "./consultationDossierContext";

/** Injecte le port du détail d'un dossier : adaptateur HTTP dans l'application, faux en mémoire en test. */
export function ConsultationDossierProvider({
  detail,
  children,
}: {
  detail: ConsultationDossier;
  children: ReactNode;
}) {
  return <ConsultationDossierContext value={detail}>{children}</ConsultationDossierContext>;
}

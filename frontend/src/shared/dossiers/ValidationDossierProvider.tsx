import type { ReactNode } from "react";
import type { ValidationDossier } from "./ValidationDossier";
import { ValidationDossierContext } from "./validationDossierContext";

/** Injecte le port de validation : adaptateur HTTP dans l'application, faux en mémoire en test. */
export function ValidationDossierProvider({
  validation,
  children,
}: {
  validation: ValidationDossier;
  children: ReactNode;
}) {
  return <ValidationDossierContext value={validation}>{children}</ValidationDossierContext>;
}

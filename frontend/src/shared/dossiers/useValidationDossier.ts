import { use } from "react";
import type { ValidationDossier } from "./ValidationDossier";
import { ValidationDossierContext } from "./validationDossierContext";

export function useValidationDossier(): ValidationDossier {
  const validation = use(ValidationDossierContext);
  if (validation === null) {
    throw new Error("useValidationDossier doit être utilisé sous un ValidationDossierProvider");
  }
  return validation;
}
